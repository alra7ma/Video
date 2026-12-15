package com.vidiohatak.linkresolver

import com.vidiohatak.domain.LinkInspectionReport
import okhttp3.OkHttpClient

class RealLinkResolver(
    okHttpClient: OkHttpClient,
    private val inspectorEngine: LinkInspectorEngine = LinkInspectorEngine(okHttpClient)
) {
    suspend fun inspectUrl(rawUrl: String): LinkInspectionReport = inspectorEngine.inspect(rawUrl)

    fun quickClassify(rawUrl: String): LinkInspectionReport = inspectorEngine.quickClassify(rawUrl)
}
