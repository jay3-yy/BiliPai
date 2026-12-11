package com.android.purebilibili.lint;

import com.android.tools.lint.checks.infrastructure.LintDetectorTest;
import com.android.tools.lint.checks.infrastructure.TestFile;
import com.android.tools.lint.detector.api.Detector;
import com.android.tools.lint.detector.api.Issue;
import java.util.List;
import org.junit.Test;

public final class OversizedComposableDetectorTest extends LintDetectorTest {
    @Override
    protected Detector getDetector() {
        return new OversizedComposableDetector();
    }

    @Override
    protected List<Issue> getIssues() {
        return List.of(OversizedComposableDetector.ISSUE);
    }

    private static final TestFile COMPOSABLE_STUB = kotlin("""
            package androidx.compose.runtime
            annotation class Composable
            """).indented();

    private static String buildStatements(int count) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append("    val v").append(i).append(" = ").append(i).append('\n');
        }
        return sb.toString();
    }

    @Test
    public void testComposableWithinLimitPasses() {
        String source = "package sample\n"
                + "import androidx.compose.runtime.Composable\n"
                + "@Composable\n"
                + "fun CompactScreen() {\n"
                + buildStatements(50)
                + "}\n";
        lint().files(COMPOSABLE_STUB, kotlin("src/main/java/sample/CompactScreen.kt", source))
                .allowMissingSdk()
                .run()
                .expectClean();
    }

    @Test
    public void testOversizedComposableReportsError() {
        String source = "package sample\n"
                + "import androidx.compose.runtime.Composable\n"
                + "@Composable\n"
                + "fun HugeScreen() {\n"
                + buildStatements(610)
                + "}\n";
        lint().files(COMPOSABLE_STUB, kotlin("src/main/java/sample/HugeScreen.kt", source))
                .allowMissingSdk()
                .run()
                .expectErrorCount(1);
    }

    @Test
    public void testNonComposableLargeFunctionIgnored() {
        String source = "package sample\n"
                + "fun HugePlainHelper() {\n"
                + buildStatements(650)
                + "}\n";
        lint().files(COMPOSABLE_STUB, kotlin("src/main/java/sample/HugePlainHelper.kt", source))
                .allowMissingSdk()
                .run()
                .expectClean();
    }

    @Test
    public void testCommentsAndBlankLinesDoNotTriggerLimit() {
        StringBuilder sb = new StringBuilder();
        sb.append("package sample\n");
        sb.append("import androidx.compose.runtime.Composable\n");
        sb.append("@Composable\n");
        sb.append("fun WellDocumentedScreen() {\n");
        for (int i = 0; i < 400; i++) {
            sb.append("    // comment line ").append(i).append("\n\n");
        }
        sb.append(buildStatements(100));
        sb.append("}\n");
        lint().files(COMPOSABLE_STUB, kotlin("src/main/java/sample/WellDocumentedScreen.kt", sb.toString()))
                .allowMissingSdk()
                .run()
                .expectClean();
    }
}
