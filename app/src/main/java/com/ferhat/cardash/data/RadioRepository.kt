package com.ferhat.cardash.data

import com.ferhat.cardash.model.RadioStation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

/**
 * Populer Turkiye radyo kanallari (yedek akis destekli) + acik kaynak radio-browser.info API birlesimi.
 */
object RadioRepository {

    val popularTurkishStations = listOf(
        RadioStation(
            name = "Radyo 7",
            // Kesintisiz dogrudan Icecast AAC+ akisi ana kaynak, HLS oturumlu akis yedek
            url = "http://46.20.3.250/;stream",
            backupUrl = "https://moondigitalmaster.radyotvonline.net/radyo7/playlist.m3u8",
            tags = "pop, slow, arabesk"
        ),
        RadioStation(
            name = "Kral FM",
            url = "https://dygedge2.radyotvonline.net/kralfm/playlist.m3u8",
            backupUrl = "http://46.20.3.204:80/",
            tags = "arabesk, turkce"
        ),
        RadioStation(
            name = "Kral Pop",
            url = "https://ssldyg.radyotvonline.com/smil/smil:kralpop.smil/playlist.m3u8",
            tags = "turkce pop"
        ),
        RadioStation(
            name = "Power Türk",
            url = "https://live.powerapp.com.tr/powerturk/abr/powerturk/128/playlist.m3u8",
            backupUrl = "http://icast.powergroup.com.tr/PowerTurk/mpeg/128/home",
            tags = "turkce pop"
        ),
        RadioStation(
            name = "Power FM",
            url = "https://live.powerapp.com.tr/powerfmadver/mpeg/icecast.audio",
            tags = "yabanci pop, hit"
        ),
        RadioStation(
            name = "Süper FM",
            url = "https://playerservices.streamtheworld.com/api/livestream-redirect/SUPER_FM_SC",
            backupUrl = "http://25243.live.streamtheworld.com/SUPER_FMAAC_SC",
            tags = "turkce pop, hit"
        ),
        RadioStation(
            name = "Metro FM",
            url = "https://playerservices.streamtheworld.com/api/livestream-redirect/METRO_FM_SC",
            backupUrl = "http://25643.live.streamtheworld.com/METRO_FMAAC_SC",
            tags = "yabanci pop, dance"
        ),
        RadioStation(
            name = "JoyTürk",
            url = "https://playerservices.streamtheworld.com/api/livestream-redirect/JOY_TURK_ITUNES.mp3",
            backupUrl = "https://playerservices.streamtheworld.com/api/livestream-redirect/JOY_TURK_SC",
            tags = "turkce slow, pop"
        ),
        RadioStation(
            name = "Slow Türk",
            url = "https://r3.rocketcdn.com/slowturk/abr/playlist.m3u8",
            backupUrl = "https://radyo.duhnet.tv/ak_dtvh_slowturk",
            tags = "turkce slow"
        ),
        RadioStation(
            name = "Best FM",
            url = "https://ssldyg.radyotvonline.com/best/bestfm.stream/playlist.m3u8",
            tags = "turkce pop, talk"
        ),
        RadioStation(
            name = "Alem FM",
            url = "https://turkmedya.radyotvonline.net/alemfmaac",
            tags = "turkce pop, sohbet"
        ),
        RadioStation(
            name = "Radyo D",
            url = "https://radyo.duhnet.tv/radyod",
            tags = "turkce pop"
        ),
        RadioStation(
            name = "Show Radyo",
            url = "http://showradyo.radyotvonline.net/showradyoaac/",
            tags = "turkce pop, hit"
        ),
        RadioStation(
            name = "Radyo Fenomen",
            url = "https://live.radyofenomen.com/fenomen/128/icecast.audio",
            tags = "pop, dance, hit"
        ),
        RadioStation(
            name = "Radyo Viva",
            url = "https://moondigitaledge.radyotvonline.net/radyoviva/playlist.m3u8",
            backupUrl = "https://edge1.radyotvonline.net/shoutcast/play/radyoviva",
            tags = "turkce pop"
        ),
        RadioStation(
            name = "Pal FM",
            url = "https://ssl4.radyotvonline.com/radyohome/palfmhome.stream/playlist.m3u8",
            backupUrl = "http://shoutcast.radyogrup.com:1030/stream",
            tags = "turkce pop"
        ),
        RadioStation(
            name = "Baba Radyo",
            url = "http://officialbabaradyo.radyotvonline.net/babaofficial",
            backupUrl = "http://46.20.7.116/",
            tags = "arabesk, nostalji"
        ),
        RadioStation(
            name = "Virgin Radio Türkiye",
            url = "http://28933.live.streamtheworld.com/VIRGIN_RADIO_SC",
            backupUrl = "http://20043.live.streamtheworld.com/VIRGIN_RADIOAAC_SC",
            tags = "yabanci pop, rock"
        ),
        RadioStation(
            name = "TRT FM",
            url = "https://trt.radyotvonline.net/trtfm",
            tags = "pop, turkce"
        ),
        RadioStation(
            name = "TRT Türkü",
            url = "https://rd-trtturku.medya.trt.com.tr/master_128.m3u8",
            tags = "turku, halk muzigi"
        ),
        RadioStation(
            name = "TRT Nağme",
            url = "https://rd-trtnagme.medya.trt.com.tr/master.m3u8",
            tags = "turk sanat muzigi"
        ),
        RadioStation(
            name = "TRT Radyo 1",
            url = "https://trt.radyotvonline.net/trt1",
            tags = "haber, kultur, soylesi"
        ),
        RadioStation(
            name = "TRT Radyo 3",
            url = "https://trt.radyotvonline.net/trtradyo3",
            tags = "klasik, caz"
        )
    )

    // Geriye donuk uyumluluk icin alias
    val fallbackStations: List<RadioStation> get() = popularTurkishStations

    suspend fun fetchTurkishStations(limit: Int = 40): List<RadioStation> =
        withContext(Dispatchers.IO) {
            val apiStations = runCatching {
                val url = URL(
                    "https://de1.api.radio-browser.info/json/stations/bycountrycodeexact/TR" +
                        "?order=clickcount&reverse=true&hidebroken=true&limit=$limit"
                )
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 6000
                    readTimeout = 6000
                    setRequestProperty("User-Agent", "CarDash-Android/0.2")
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val jsonArray = JSONArray(body)
                buildList {
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.getJSONObject(i)
                        val name = obj.optString("name").trim()
                        val streamUrl = obj.optString("url_resolved").ifBlank {
                            obj.optString("url")
                        }.trim()
                        if (name.isNotBlank() && streamUrl.startsWith("http")) {
                            add(
                                RadioStation(
                                    name = name,
                                    url = streamUrl,
                                    tags = obj.optString("tags"),
                                    country = obj.optString("countrycode", "TR")
                                )
                            )
                        }
                    }
                }
            }.getOrNull().orEmpty()

            // Oncelik secilmis populer Turk kanallarinda, ardindan tekrar etmeyen API kanallari
            val seenNames = popularTurkishStations.map { normalizeName(it.name) }.toMutableSet()
            val seenUrls = popularTurkishStations.map { it.url }.toMutableSet()
            val extra = apiStations.filter { st ->
                val norm = normalizeName(st.name)
                st.url !in seenUrls && norm !in seenNames &&
                    seenUrls.add(st.url) && seenNames.add(norm)
            }
            popularTurkishStations + extra
        }

    fun findByUrl(url: String): RadioStation? =
        popularTurkishStations.firstOrNull { it.url == url || it.backupUrl == url }

    private fun normalizeName(name: String): String =
        name.lowercase()
            .replace("ü", "u")
            .replace("ö", "o")
            .replace("ş", "s")
            .replace("ğ", "g")
            .replace("ç", "c")
            .replace("ı", "i")
            .replace(Regex("[^a-z0-9]"), "")
}
