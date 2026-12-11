package com.kelin.app.debug

import com.kelin.app.data.network.AccessTokenProvider
import com.kelin.app.data.network.KelinApiClient
import com.kelin.app.data.network.json.KelinJson
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.io.IOException
import java.net.URI
import java.util.UUID

/** Debug-only responses based on the V5 examples. The interceptor never opens a connection. */
internal class WizardFixtureApi(
    private val pageSize: Int = Int.MAX_VALUE,
    private var loseFirstWriteResponse: Boolean = false,
) : Interceptor {
    private data class Reading(val id: UUID, val kind: String, val data: String)
    private val readings = linkedMapOf<UUID, Reading>()

    fun client(http: OkHttpClient = OkHttpClient()): KelinApiClient = KelinApiClient(
        URI("https://wizard-fixture.invalid"),
        AccessTokenProvider { "wizard-fixture-token" },
        http.newBuilder().addInterceptor(this).build(),
    )

    @Synchronized
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val path = request.url.encodedPath
        var errorCode = "NOT_FOUND"
        val data = when {
            request.method == "POST" -> {
                val payload = Buffer().also { request.body?.writeTo(it) }.readUtf8()
                val body = KelinJson.api.parseToJsonElement(payload).jsonObject
                val clientId = body.getValue("client_id").jsonPrimitive.content
                val id = UUID.nameUUIDFromBytes("wizard-fixture:$clientId".encodeToByteArray())
                val question = body["question"]?.toString() ?: JsonPrimitive("Mock 问题").toString()
                readings[id]?.data ?: reading(path.substringAfterLast('/'), id, question)?.also {
                    readings[id] = it
                    if (loseFirstWriteResponse) {
                        loseFirstWriteResponse = false
                        throw IOException("Wizard fixture lost the response after writing")
                    }
                }?.data
            }
            request.method == "GET" && path == "/api/v1/wizard/readings" -> {
                val kind = request.url.queryParameter("kind")
                val rows = readings.values.filter { it.kind == kind }.asReversed()
                val cursor = request.url.queryParameter("cursor")
                val offset = if (cursor == null) 0 else
                    (1 until rows.size).firstOrNull { cursor == fixtureCursor(kind, it) }
                if (offset == null) {
                    errorCode = "INVALID_CURSOR"
                    null
                } else {
                    val page = rows.drop(offset).take(pageSize)
                    val items = page.joinToString(",") {
                        """{"id":"${it.id}","kind":"${it.kind}","created_at":"$Created","summary":"Mock 解读"}"""
                    }
                    val hasMore = offset + page.size < rows.size
                    val next = if (hasMore) JsonPrimitive(fixtureCursor(kind, offset + page.size)) else null
                    """{"items":[$items],"next_cursor":$next,"has_more":$hasMore}"""
                }
            }
            request.method == "GET" && path.startsWith("/api/v1/wizard/readings/") -> {
                readings.values.firstOrNull { it.id.toString() == path.substringAfterLast('/') }?.data
                    ?.dropLast(1)?.plus(""","created_at":"$Created"}""")
            }
            else -> null
        }
        val payload = if (data == null) {
            """"ok":false,"data":null,"error":{"code":"$errorCode","message":"wizard fixture error"}"""
        } else {
            """"ok":true,"data":$data,"error":null"""
        }
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(if (data != null) 200 else if (errorCode == "INVALID_CURSOR") 422 else 404)
            .message("Wizard fixture")
            .body("""{$payload,"request_id":"wizard-fixture","server_time":"$Created"}"""
                .toResponseBody("application/json".toMediaType()))
            .build()
    }

    private fun fixtureCursor(kind: String?, offset: Int) = "fixture+$kind/$offset &=页"

    private fun reading(path: String, id: UUID, question: String): Reading? {
        val chart = """"pillars":{"year":"甲子","month":"乙丑","day":"丙寅","hour":"丁卯"},"gender":"female","calendar":"solar","leap_month":false,"marriage":"Mock 婚姻","wealth":"Mock 财运","career":"Mock 事业""""
        val (kind, fields) = when (path) {
            "peach-blossom" -> "peach_blossom" to """$chart,"pattern":"Mock 格局","day_master":"甲""""
            "ziwei" -> "ziwei" to chart
            "divination" -> "divination" to
                """"upper":8,"lower":8,"moving_line":6,"primary_name":"坤为地","changed_name":"山地剥","question":$question,"grade":"中平签","verse":"","answer":"Mock 解签""""
            "tarot" -> "tarot" to
                """"question":$question,"cards":[{"position":"past","name":"愚者","reversed":false},{"position":"present","name":"力量","reversed":true},{"position":"future","name":"星星","reversed":false}],"past":"Mock 过去","present":"Mock 现在","future":"Mock 未来""""
            else -> return null
        }
        return Reading(id, kind, """{"id":"$id",$fields}""")
    }

    private companion object {
        const val Created = "2026-11-19T00:00:00Z"
    }
}
