package com.android.purebilibili.core.network

import java.lang.reflect.Type
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.serializer
import okhttp3.MediaType
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody
import retrofit2.Converter
import retrofit2.Retrofit

/**
 * 流式 Kotlinx Serialization Retrofit 转换器：
 * - 响应体为 UTF-8（B 站接口常规编码）时，直接通过 [Json.decodeFromStream] 从 OkHttp
 *   [ResponseBody.byteStream] 流式解码，避免先将完整 JSON 读入巨型 UTF-16 `String` 造成堆峰值与 GC 压力；
 * - 若遇非 UTF-8 字符集，回退 `ResponseBody.string()` 保证字符集兼容；
 * - 无论解码成功或失败均确保关闭 [ResponseBody]。
 */
internal class StreamingKotlinxJsonConverterFactory(
    private val json: Json,
    private val contentType: MediaType,
) : Converter.Factory() {

    override fun responseBodyConverter(
        type: Type,
        annotations: Array<out Annotation>,
        retrofit: Retrofit,
    ): Converter<ResponseBody, *> {
        val loader = json.serializersModule.serializer(type)
        return StreamingResponseBodyConverter(json, loader)
    }

    override fun requestBodyConverter(
        type: Type,
        parameterAnnotations: Array<out Annotation>,
        methodAnnotations: Array<out Annotation>,
        retrofit: Retrofit,
    ): Converter<*, RequestBody> {
        val saver = json.serializersModule.serializer(type)
        return StringRequestBodyConverter(json, contentType, saver)
    }

    private class StreamingResponseBodyConverter<T>(
        private val json: Json,
        private val loader: DeserializationStrategy<T>,
    ) : Converter<ResponseBody, T> {
        @OptIn(ExperimentalSerializationApi::class)
        override fun convert(value: ResponseBody): T = value.use { body ->
            val charset = body.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
            if (charset == Charsets.UTF_8) {
                json.decodeFromStream(loader, body.byteStream())
            } else {
                json.decodeFromString(loader, body.string())
            }
        }
    }

    private class StringRequestBodyConverter<T>(
        private val json: Json,
        private val contentType: MediaType,
        private val saver: SerializationStrategy<T>,
    ) : Converter<T, RequestBody> {
        override fun convert(value: T): RequestBody =
            json.encodeToString(saver, value).toRequestBody(contentType)
    }
}

fun Json.asStreamingConverterFactory(contentType: MediaType): Converter.Factory =
    StreamingKotlinxJsonConverterFactory(this, contentType)
