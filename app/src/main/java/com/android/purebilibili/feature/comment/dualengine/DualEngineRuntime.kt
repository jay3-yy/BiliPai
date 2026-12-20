package com.android.purebilibili.feature.comment.dualengine

import android.content.Context
import com.android.purebilibili.data.repository.dualengine.DualEngineAiScorer
import com.android.purebilibili.data.repository.dualengine.DualEngineAiStore
import com.android.purebilibili.data.repository.dualengine.DualEngineModelPack
import java.io.File

object DualEngineRuntime {
    fun install(context: Context) {
        val app = context.applicationContext
        DualEngineLocalOnnx.appContext = app
        DualEngineModelStore.attach(app)
        DualEngineAiStore.scorer = DualEngineAiScorer { texts ->
            DualEngineLocalOnnx.predictBatch(DualEngineModelStore.modelDir.absolutePath, texts)
        }
        DualEngineAiStore.readyChecker = {
            DualEngineModelPack.isReady(DualEngineModelStore.modelDir) &&
                DualEngineOrtLoader.hasRuntime(DualEngineModelStore.modelDir.absolutePath)
        }
    }

    fun modelDir(context: Context): File = File(context.applicationContext.filesDir, DualEngineModelPack.MODEL_DIR_NAME)
}
