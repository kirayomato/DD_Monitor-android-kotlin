package com.hyc.dd_monitor.utils

import okhttp3.Headers
import org.json.JSONObject
import java.math.BigInteger
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.TreeMap

object LiveAppPlayInfo {

    private const val BASE_URL =
        "https://api.live.bilibili.com/xlive/app-room/v2/index/getRoomPlayInfo"
    private const val APP_KEY = "1d8b6e7d45233436"
    private const val APP_SEC = "560c52ccd288fed045859ed18bffd973"

    const val USER_AGENT =
        "Mozilla/5.0 BiliDroid/6.64.0 (bbcallen@gmail.com) os/android mobi_app/android build/6640400 channel/bili innerVer/6640400 osVer/6.0.1 network/2"

    val appHeaders: Headers = Headers.Builder()
        .add("User-Agent", USER_AGENT)
        .add("Referer", "https://live.bilibili.com/")
        .add("Accept", "application/json, text/plain, */*")
        .build()

    val streamHeaders: Headers = Headers.Builder()
        .add("User-Agent", USER_AGENT)
        .add("Referer", "https://live.bilibili.com/")
        .build()

    // format 为 "flv" 或 "hls"；HLS 是分片流，不能按裸字节录制
    data class PlayInfo(val urls: List<String>, val currentQn: Int, val format: String)

    // only_audio 只有 App 接口支持，Web 接口传了也不生效
    fun playInfoUrl(roomId: String, qn: Int, onlyAudio: Boolean = true): String {
        val params = TreeMap<String, String>()
        params["actionKey"] = "appkey"
        params["appkey"] = APP_KEY
        params["build"] = "6640400"
        params["channel"] = "bili"
        params["codec"] = "0,1"
        params["device"] = "android"
        params["device_name"] = "Unknown"
        params["disable_rcmd"] = "0"
        params["dolby"] = "1"
        params["format"] = "0,1,2"
        params["free_type"] = "0"
        params["http"] = "1"
        params["mask"] = "0"
        params["mobi_app"] = "android"
        params["need_hdr"] = "0"
        params["no_playurl"] = "0"
        params["only_audio"] = if (onlyAudio) "1" else "0"
        params["only_video"] = "0"
        params["platform"] = "android"
        params["play_type"] = "0"
        params["protocol"] = "0,1"
        params["qn"] = qn.toString()
        params["room_id"] = roomId
        params["ts"] = (System.currentTimeMillis() / 1000).toString()

        val query = params.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
        }
        return "$BASE_URL?$query&sign=${md5(query + APP_SEC)}"
    }

    fun parsePlayInfo(body: String, fallbackQn: Int): PlayInfo {
        val jo = JSONObject(body)
        val code = jo.optInt("code", -1)
        require(code == 0) { "Return Code Error:$code" }
        val data = jo.optJSONObject("data")
            ?: throw IllegalStateException("无播放信息")
        val playurl = data.optJSONObject("playurl_info")?.optJSONObject("playurl")
            ?: throw IllegalStateException("房间未开播或不下发播放地址")

        // 优先 FLV：可延续裸字节录制；部分房间只下发 HLS，只能退而求其次
        var urls = collectUrls(playurl, "http_stream", "flv", arrayOf("avc"))
        var format = "flv"
        if (urls.isEmpty()) {
            urls = collectUrls(playurl, "http_hls", "fmp4", arrayOf("avc", "hevc"))
            format = "hls"
        }
        if (urls.isEmpty()) throw IllegalStateException("no playable url in response")

        val currentQn = playurl.optInt("current_qn", 0)
            .takeIf { it > 0 }
            ?: data.optInt("current_qn", 0).takeIf { it > 0 }
            ?: fallbackQn
        return PlayInfo(urls.distinct(), currentQn, format)
    }

    private fun collectUrls(
        playurl: JSONObject,
        protocolName: String,
        formatName: String,
        codecNames: Array<String>
    ): List<String> {
        val urls = mutableListOf<String>()
        val streams = playurl.optJSONArray("stream") ?: return urls
        for (i in 0 until streams.length()) {
            val stream = streams.optJSONObject(i) ?: continue
            if (stream.optString("protocol_name") != protocolName) continue
            val formats = stream.optJSONArray("format") ?: continue
            for (j in 0 until formats.length()) {
                val format = formats.optJSONObject(j) ?: continue
                if (format.optString("format_name") != formatName) continue
                val codecs = format.optJSONArray("codec") ?: continue
                for (k in 0 until codecs.length()) {
                    val codec = codecs.optJSONObject(k) ?: continue
                    if (codec.optString("codec_name") !in codecNames) continue
                    val baseUrl = codec.optString("base_url")
                    if (baseUrl.isEmpty()) continue
                    val urlInfos = codec.optJSONArray("url_info") ?: continue
                    for (m in 0 until urlInfos.length()) {
                        val info = urlInfos.optJSONObject(m) ?: continue
                        val host = info.optString("host")
                        if (host.isEmpty()) continue
                        urls.add(host + baseUrl + info.optString("extra"))
                    }
                }
            }
        }
        return urls
    }

    private fun md5(input: String): String {
        val md = MessageDigest.getInstance("MD5")
        return BigInteger(1, md.digest(input.toByteArray())).toString(16).padStart(32, '0')
    }
}
