package com.android.purebilibili.feature.comment.dualengine

import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.lang.reflect.Method

/** Loads downloaded ONNX Runtime .so files without packaging them in the APK. */
object DualEngineOrtLoader {
    private const val TAG = "BiliPaiDualEngineAI"
    private val lock = Any()
    @Volatile private var loaded = false

    fun preferredAbi(): String {
        return Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
    }

    fun runtimeDir(modelDir: String): File = File(modelDir, "runtime")

    fun hasRuntime(modelDir: String?): Boolean {
        if (modelDir.isNullOrBlank()) return false
        val dir = runtimeDir(modelDir)
        val ort = File(dir, "libonnxruntime.so")
        val jni = File(dir, "libonnxruntime4j_jni.so")
        return ort.isFile && ort.length() > 1024L && jni.isFile && jni.length() > 1024L
    }

    fun ensureLoaded(context: Context, modelDir: String?): Boolean {
        if (modelDir.isNullOrBlank()) return false
        synchronized(lock) {
            if (loaded) return true
            if (!hasRuntime(modelDir)) return false
            val dir = runtimeDir(modelDir)
            return try {
                val ort = File(dir, "libonnxruntime.so")
                val jni = File(dir, "libonnxruntime4j_jni.so")
                prepareNativeLibrary(ort)
                prepareNativeLibrary(jni)
                val loader = runtimeClassLoader(context)
                installNativeLibraryDir(loader, dir)
                val foundOrt = findLibrary(loader, "onnxruntime")
                val foundJni = findLibrary(loader, "onnxruntime4j_jni")
                Log.i(TAG, "Native library lookup: onnxruntime=$foundOrt, jni=$foundJni")
                if (foundJni.isNullOrBlank()) {
                    error("ClassLoader 找不到已下载的 libonnxruntime4j_jni.so")
                }
                System.load(ort.absolutePath)
                System.load(jni.absolutePath)
                System.loadLibrary("onnxruntime4j_jni")
                loaded = true
                Log.i(TAG, "Hot-loaded ONNX Runtime from ${dir.absolutePath}")
                true
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to hot-load ONNX Runtime: ${t.message}", t)
                false
            }
        }
    }

    private fun runtimeClassLoader(context: Context): ClassLoader {
        return DualEngineOrtLoader::class.java.classLoader
            ?: context.classLoader
            ?: ClassLoader.getSystemClassLoader()
    }

    private fun prepareNativeLibrary(file: File) {
        file.setReadable(true, false)
        file.setWritable(false, false)
        file.setExecutable(true, false)
        if (file.canWrite()) {
            android.system.Os.chmod(file.absolutePath, 365)
        }
        if (file.canWrite()) {
            error("运行库文件仍可写，系统拒绝加载: ${file.absolutePath}")
        }
    }

    private fun installNativeLibraryDir(classLoader: ClassLoader, folder: File) {
        val pathListField = findField(classLoader.javaClass, "pathList")
            ?: findField(Class.forName("dalvik.system.BaseDexClassLoader"), "pathList")
            ?: error("BaseDexClassLoader.pathList is unavailable")
        pathListField.isAccessible = true
        val pathList = pathListField.get(classLoader)
            ?: error("BaseDexClassLoader.pathList is null")

        tryAddNativePath(pathList, folder)

        val dirsField = findField(pathList.javaClass, "nativeLibraryDirectories")
            ?: error("DexPathList.nativeLibraryDirectories is unavailable")
        dirsField.isAccessible = true
        val libDirs = mutableListOf<File>()
        when (val value = dirsField.get(pathList)) {
            is MutableList<*> -> value.filterIsInstance<File>().forEach(libDirs::add)
            is Array<*> -> value.filterIsInstance<File>().forEach(libDirs::add)
            is List<*> -> value.filterIsInstance<File>().forEach(libDirs::add)
        }
        val folderPath = folder.absolutePath
        if (libDirs.none { it.absolutePath == folderPath }) {
            libDirs.add(0, folder)
        }
        val systemDirsField = findField(pathList.javaClass, "systemNativeLibraryDirectories")
        if (systemDirsField != null) {
            systemDirsField.isAccessible = true
            when (val value = systemDirsField.get(pathList)) {
                is Array<*> -> value.filterIsInstance<File>().forEach { dir ->
                    if (libDirs.none { it.absolutePath == dir.absolutePath }) libDirs.add(dir)
                }
                is List<*> -> value.filterIsInstance<File>().forEach { dir ->
                    if (libDirs.none { it.absolutePath == dir.absolutePath }) libDirs.add(dir)
                }
            }
        }
        if (!dirsField.type.isArray) {
            runCatching { dirsField.set(pathList, libDirs) }
        } else {
            runCatching { dirsField.set(pathList, libDirs.toTypedArray()) }
        }

        val elementsField = findField(pathList.javaClass, "nativeLibraryPathElements")
            ?: error("DexPathList.nativeLibraryPathElements is unavailable")
        elementsField.isAccessible = true
        val rebuilt = makeNativeLibraryPathElements(pathList, libDirs)
            ?: error("Unable to rebuild nativeLibraryPathElements")
        if (rebuilt.javaClass != elementsField.type) {
            error(
                "nativeLibraryPathElements type mismatch: expected ${elementsField.type.name}, " +
                    "got ${rebuilt.javaClass.name}",
            )
        }
        elementsField.set(pathList, rebuilt)
    }

    private fun tryAddNativePath(pathList: Any, folder: File) {
        val method = findMethod(pathList.javaClass, "addNativePath", Collection::class.java) ?: return
        runCatching {
            method.isAccessible = true
            method.invoke(pathList, listOf(folder.absolutePath))
        }.onFailure {
            Log.w(TAG, "addNativePath failed: ${it.message}")
        }
    }

    private fun makeNativeLibraryPathElements(pathList: Any, libDirs: List<File>): Any? {
        val method = pathList.javaClass.declaredMethods.firstOrNull { candidate ->
            candidate.name == "makePathElements" &&
                candidate.parameterTypes.size == 1 &&
                List::class.java.isAssignableFrom(candidate.parameterTypes[0])
        } ?: return null
        method.isAccessible = true
        return method.invoke(null, libDirs)
    }

    private fun findLibrary(classLoader: ClassLoader, name: String): String? {
        val method = findMethod(ClassLoader::class.java, "findLibrary", String::class.java)
            ?: return null
        return runCatching {
            method.isAccessible = true
            method.invoke(classLoader, name) as? String
        }.getOrNull()
    }

    private fun findField(type: Class<*>, name: String): java.lang.reflect.Field? {
        var current: Class<*>? = type
        while (current != null) {
            try {
                return current.getDeclaredField(name)
            } catch (_: NoSuchFieldException) {
                current = current.superclass
            }
        }
        return null
    }

    private fun findMethod(type: Class<*>, name: String, vararg params: Class<*>): Method? {
        var current: Class<*>? = type
        while (current != null) {
            try {
                return current.getDeclaredMethod(name, *params)
            } catch (_: NoSuchMethodException) {
                current = current.superclass
            }
        }
        return null
    }
}
