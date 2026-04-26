package com.tv.tvbrowser

import java.net.HttpURLConnection
import java.net.URL

object NetworkUtils {
    /**
     * 严格检测直播源有效性
     * 原则：只要出现任何异常、不匹配或疑似错误页，均视为无效 (false)
     */
    fun isPlayableRobustly(urlString: String): Boolean {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(urlString)
            connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 3000
            connection.readTimeout = 3000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
            
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) return false
            
            val contentType = connection.contentType?.lowercase() ?: ""
            // 严格排除 HTML (确认非视频流)。
            // 注意：不排除 text/plain，因为很多 M3U8 返回的是这个类型。
            if (contentType.contains("text/html")) return false

            val inputStream = connection.inputStream
            val buffer = ByteArray(2048)
            val bytesRead = inputStream.read(buffer)
            
            // 数据量检查：有效的流媒体首包不应过小。降至 50 字节以兼容极简 M3U8。
            if (bytesRead < 50) return false
            
            val contentPrefix = String(buffer, 0, bytesRead)
            
            // 特征识别 (满足其一即可)
            
            // 1. HLS 签名
            if (contentPrefix.contains("#EXTM3U")) return true
            
            // 2. MPEG-TS 同步字节 (首字节 0x47)
            if (buffer[0] == 0x47.toByte()) return true
            
            // 3. 常见容器签名
            if (contentPrefix.contains("ftyp") || contentPrefix.contains("FLV")) return true
            
            // 4. Content-Type 兜底 (确认为视频流)
            if (contentType.contains("video/") || contentType.contains("mpegurl") || contentType.contains("application/x-mpegurl")) {
                return true
            }

            false
        } catch (e: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }
}
