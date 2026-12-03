package com.kyant.backdrop

import android.os.Build

sealed interface RuntimeShaderCache {

    fun obtainRuntimeShader(key: String, string: String): RuntimeShader
}

internal class RuntimeShaderCacheImpl : RuntimeShaderCache {

    private val runtimeShaders = mutableMapOf<String, RuntimeShader>()

    override fun obtainRuntimeShader(key: String, string: String): RuntimeShader {
        return runtimeShaders.getOrPut(key) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                throw UnsupportedOperationException("RuntimeShader needs Android 13")
            }
            RuntimeShader(string)
        }
    }

    fun clear() {
        runtimeShaders.clear()
    }
}
