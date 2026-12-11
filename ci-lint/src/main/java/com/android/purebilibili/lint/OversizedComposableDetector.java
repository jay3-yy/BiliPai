package com.android.purebilibili.lint;

import com.android.tools.lint.client.api.UElementHandler;
import com.android.tools.lint.detector.api.Category;
import com.android.tools.lint.detector.api.Detector;
import com.android.tools.lint.detector.api.Implementation;
import com.android.tools.lint.detector.api.Issue;
import com.android.tools.lint.detector.api.JavaContext;
import com.android.tools.lint.detector.api.Scope;
import com.android.tools.lint.detector.api.Severity;
import com.android.tools.lint.detector.api.SourceCodeScanner;
import com.android.tools.lint.detector.api.SourceSetType;
import com.intellij.psi.PsiElement;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.kotlin.psi.KtAnnotationEntry;
import org.jetbrains.kotlin.psi.KtExpression;
import org.jetbrains.kotlin.psi.KtNamedFunction;
import org.jetbrains.uast.UElement;
import org.jetbrains.uast.UMethod;

/**
 * Guards against monolithic @Composable functions whose compiled Dalvik bytecode can exceed ART's
 * huge-method AOT threshold (10,000 code units) or 16,384 compiler limit.
 */
public final class OversizedComposableDetector extends Detector implements SourceCodeScanner {
    static final int MAX_EFFECTIVE_LINES = 600;
    private static final String BASELINE_RELATIVE_PATH = "scripts/oversized_composable_baseline.properties";

    private static final Map<File, Map<String, Integer>> BASELINE_CACHE = new ConcurrentHashMap<>();

    public static final Issue ISSUE = Issue.create(
            "BiliPaiOversizedComposable",
            "Oversized @Composable function risks exceeding ART huge-method threshold",
            "Large @Composable functions inflate Compose compiler codegen and register pressure, "
                    + "causing the compiled DEX method to exceed ART's 10,000 code-unit AOT cutoff "
                    + "(or the 16,384 compiler limit) and fall back to interpretation. Split large "
                    + "screens, overlays, effects, and dialogs into independent non-inline top-level "
                    + "@Composable functions with compact state holders. Legacy oversized functions "
                    + "are tracked in scripts/oversized_composable_baseline.properties under a ratchet "
                    + "policy (shrink-only).",
            Category.PERFORMANCE,
            7,
            Severity.ERROR,
            new Implementation(OversizedComposableDetector.class, Scope.JAVA_FILE_SCOPE));

    @Override
    public List<Class<? extends UElement>> getApplicableUastTypes() {
        return List.of(UMethod.class);
    }

    @Override
    public UElementHandler createUastHandler(JavaContext context) {
        if (context.isTestSource() || context.getSourceSetType() != SourceSetType.MAIN) {
            return null;
        }
        Map<String, Integer> baseline = loadBaseline(context.file);
        return new UElementHandler() {
            @Override
            public void visitMethod(UMethod node) {
                PsiElement source = node.getSourcePsi();
                if (!(source instanceof KtNamedFunction ktFunction)) {
                    return;
                }
                if (!isComposable(ktFunction)) {
                    return;
                }
                KtExpression body = ktFunction.getBodyExpression();
                if (body == null) {
                    return;
                }
                int effectiveLines = countEffectiveLines(body.getText());
                if (effectiveLines <= MAX_EFFECTIVE_LINES) {
                    return;
                }
                String name = ktFunction.getName();
                if (name == null || name.isEmpty()) {
                    return;
                }
                String pkg = context.getUastFile().getPackageName();
                String fileName = context.file.getName();
                String key = pkg.isEmpty()
                        ? fileName + ":" + name
                        : pkg + "." + fileName + ":" + name;

                Integer baselineLimit = baseline.get(key);
                if (baselineLimit != null) {
                    if (effectiveLines <= baselineLimit) {
                        return;
                    }
                    context.report(
                            ISSUE,
                            node,
                            context.getNameLocation(node),
                            "@Composable `" + name + "` grew to " + effectiveLines
                                    + " effective lines (ratchet baseline limit: " + baselineLimit
                                    + "). Split new logic into independent non-inline top-level "
                                    + "@Composable functions instead of expanding this function.");
                    return;
                }

                context.report(
                        ISSUE,
                        node,
                        context.getNameLocation(node),
                        "@Composable `" + name + "` has " + effectiveLines
                                + " effective lines (limit: " + MAX_EFFECTIVE_LINES
                                + "). Split into independent non-inline top-level @Composable "
                                + "functions to stay below ART's 10,000 DEX code-unit AOT cutoff.");
            }
        };
    }

    private static boolean isComposable(KtNamedFunction fn) {
        for (KtAnnotationEntry entry : fn.getAnnotationEntries()) {
            var shortName = entry.getShortName();
            if (shortName != null && "Composable".equals(shortName.asString())) {
                return true;
            }
        }
        return false;
    }

    static int countEffectiveLines(String bodyText) {
        if (bodyText == null || bodyText.isEmpty()) {
            return 0;
        }
        int count = 0;
        int len = bodyText.length();
        int start = 0;
        while (start <= len) {
            int nl = bodyText.indexOf('\n', start);
            int end = nl < 0 ? len : nl;
            if (isEffectiveLine(bodyText, start, end)) {
                count++;
            }
            if (nl < 0) {
                break;
            }
            start = nl + 1;
        }
        return count;
    }

    private static boolean isEffectiveLine(String text, int start, int end) {
        int i = start;
        while (i < end) {
            char c = text.charAt(i);
            if (c != ' ' && c != '\t' && c != '\r') {
                break;
            }
            i++;
        }
        if (i >= end) {
            return false;
        }
        char first = text.charAt(i);
        if (first == '*') {
            return false;
        }
        if (first == '/' && i + 1 < end) {
            char second = text.charAt(i + 1);
            if (second == '/' || second == '*') {
                return false;
            }
        }
        return true;
    }

    private static Map<String, Integer> loadBaseline(File sourceFile) {
        File dir = sourceFile.getAbsoluteFile().getParentFile();
        while (dir != null) {
            File candidate = new File(dir, BASELINE_RELATIVE_PATH);
            if (candidate.isFile()) {
                return BASELINE_CACHE.computeIfAbsent(candidate, OversizedComposableDetector::parseBaseline);
            }
            dir = dir.getParentFile();
        }
        return Collections.emptyMap();
    }

    private static Map<String, Integer> parseBaseline(File file) {
        Map<String, Integer> map = new HashMap<>();
        try {
            List<String> lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
            for (String raw : lines) {
                String line = raw.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int eq = line.lastIndexOf('=');
                if (eq <= 0 || eq >= line.length() - 1) {
                    continue;
                }
                String key = line.substring(0, eq).trim();
                String val = line.substring(eq + 1).trim();
                try {
                    map.put(key, Integer.parseInt(val));
                } catch (NumberFormatException ignored) {
                    // Ignore malformed baseline entries.
                }
            }
        } catch (IOException ignored) {
            return Collections.emptyMap();
        }
        return Collections.unmodifiableMap(map);
    }
}
