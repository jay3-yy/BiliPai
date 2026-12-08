package com.android.purebilibili.core.network

import okhttp3.Interceptor
import okhttp3.Response
import okhttp3.brotli.BrotliInterceptor

/** 普通响应协商 br/gzip；分段媒体请求与 gRPC 帧请求保留各自原有编码语义。 */
internal object ResponseCompressionInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val contentType = request.header("Content-Type") ?: request.body?.contentType()?.toString()
        val isGrpc = contentType?.startsWith("application/grpc", ignoreCase = true) == true
        return if (request.header("Range") != null || isGrpc) {
            chain.proceed(request)
        } else {
            BrotliInterceptor.intercept(chain)
        }
    }
}
