package com.tvhelper.app.data

import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.StreamSource
import com.tvhelper.app.model.StreamType

/**
 * Curated list of legal, free-to-air Turkish television channels with fast direct PNG logos
 * and dual-engine (official HLS + official YouTube Live) failover sources.
 */
object DefaultChannels {

    const val OPEN_TR_M3U_URL = "https://iptv-org.github.io/iptv/countries/tr.m3u"
    private const val LOGO_CDN = "https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/turkey"

    val list: List<Channel> = listOf(
        // --- ULUSAL ---
        Channel(
            id = "trt1",
            number = 1,
            name = "TRT 1",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/trt-1-tr.png",
            epgId = "TRT1.tr",
            sources = listOf(
                StreamSource("https://tv-trt1.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT Resmi HLS"),
                StreamSource("https://www.youtube.com/@trt1/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            ),
            isFavorite = true
        ),
        Channel(
            id = "atv",
            number = 2,
            name = "ATV",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/atv-tr.png",
            epgId = "ATV.tr",
            sources = listOf(
                StreamSource("https://www.youtube.com/@atv/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            ),
            isFavorite = true
        ),
        Channel(
            id = "kanald",
            number = 3,
            name = "Kanal D",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/kanal-d-tr.png",
            epgId = "KanalD.tr",
            sources = listOf(
                StreamSource("https://demiroren-live.daioncdn.net/kanald/kanald.m3u8", StreamType.HLS, "Resmi HLS"),
                StreamSource("https://www.youtube.com/@kanald/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            ),
            isFavorite = true
        ),
        Channel(
            id = "showtv",
            number = 4,
            name = "Show TV",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/show-tv-tr.png",
            epgId = "ShowTV.tr",
            sources = listOf(
                StreamSource("https://ciner-live.daioncdn.net/showtv/showtv.m3u8", StreamType.HLS, "Resmi HLS"),
                StreamSource("https://www.youtube.com/@showtv/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            ),
            isFavorite = true
        ),
        Channel(
            id = "startv",
            number = 5,
            name = "Star TV",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/star-tv-tr.png",
            epgId = "StarTV.tr",
            sources = listOf(
                StreamSource("https://dogus-live.daioncdn.net/startv/startv.m3u8", StreamType.HLS, "Resmi HLS"),
                StreamSource("https://www.youtube.com/@startv/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "nowtv",
            number = 6,
            name = "NOW",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/now-tr.png",
            epgId = "NOW.tr",
            sources = listOf(
                StreamSource("https://www.youtube.com/@nowtvturkiye/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "tv8",
            number = 7,
            name = "TV8",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/tv8-tr.png",
            epgId = "TV8.tr",
            sources = listOf(
                StreamSource("https://tv8-live.daioncdn.net/tv8/tv8.m3u8", StreamType.HLS, "Resmi HLS"),
                StreamSource("https://www.youtube.com/@tv8/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "kanal7",
            number = 8,
            name = "Kanal 7",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/kanal-7-tr.png",
            epgId = "Kanal7.tr",
            sources = listOf(
                StreamSource("https://kanal7-live.daioncdn.net/kanal7/kanal7.m3u8", StreamType.HLS, "Resmi HLS"),
                StreamSource("https://www.youtube.com/@kanal7/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "trt2",
            number = 9,
            name = "TRT 2",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/trt-2-tr.png",
            epgId = "TRT2.tr",
            sources = listOf(
                StreamSource("https://tv-trt2.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT Resmi HLS"),
                StreamSource("https://www.youtube.com/@trt2/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "tv360",
            number = 10,
            name = "360",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/360-tr.png",
            epgId = "360.tr",
            sources = listOf(
                StreamSource("https://turkmedya-live.ercdn.net/tv360/tv360.m3u8", StreamType.HLS, "Resmi HLS"),
                StreamSource("https://www.youtube.com/@tv360comtr/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),

        // --- HABER ---
        Channel(
            id = "trthaber",
            number = 11,
            name = "TRT Haber",
            category = "Haber",
            logoUrl = "$LOGO_CDN/trt-haber-tr.png",
            epgId = "TRTHaber.tr",
            sources = listOf(
                StreamSource("https://tv-trthaber.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT Resmi HLS"),
                StreamSource("https://www.youtube.com/@trthaber/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            ),
            isFavorite = true
        ),
        Channel(
            id = "ntv",
            number = 12,
            name = "NTV",
            category = "Haber",
            logoUrl = "$LOGO_CDN/ntv-tr.png",
            epgId = "NTV.tr",
            sources = listOf(
                StreamSource("https://dogus-live.daioncdn.net/ntv/ntv.m3u8", StreamType.HLS, "Resmi HLS"),
                StreamSource("https://www.youtube.com/@NTV/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "haberturk",
            number = 13,
            name = "Habertürk",
            category = "Haber",
            logoUrl = "$LOGO_CDN/haberturk-tr.png",
            epgId = "HaberturkTV.tr",
            sources = listOf(
                StreamSource("https://ciner-live.daioncdn.net/haberturktv/haberturktv.m3u8", StreamType.HLS, "Resmi HLS"),
                StreamSource("https://www.youtube.com/@HaberturkTV/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "cnnturk",
            number = 14,
            name = "CNN Türk",
            category = "Haber",
            logoUrl = "$LOGO_CDN/cnn-turk-tr.png",
            epgId = "CNNTurk.tr",
            sources = listOf(
                StreamSource("https://www.youtube.com/@cnnturk/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "ahaber",
            number = 15,
            name = "A Haber",
            category = "Haber",
            logoUrl = "$LOGO_CDN/a-haber-tr.png",
            epgId = "AHaber.tr",
            sources = listOf(
                StreamSource("https://www.youtube.com/@ahaber/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "halktv",
            number = 16,
            name = "Halk TV",
            category = "Haber",
            logoUrl = "$LOGO_CDN/halk-tv-tr.png",
            epgId = "HalkTV.tr",
            sources = listOf(
                StreamSource("https://halktv-live.daioncdn.net/halktv/halktv.m3u8", StreamType.HLS, "Resmi HLS"),
                StreamSource("https://www.youtube.com/@halktvcomtr/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "sozcutv",
            number = 17,
            name = "Sözcü TV",
            category = "Haber",
            logoUrl = "$LOGO_CDN/sozcu-tv-tr.png",
            epgId = "SozcuTV.tr",
            sources = listOf(
                StreamSource("https://www.youtube.com/@sozcutv/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "haberglobal",
            number = 18,
            name = "Haber Global",
            category = "Haber",
            logoUrl = "$LOGO_CDN/haber-global-tr.png",
            epgId = "HaberGlobal.tr",
            sources = listOf(
                StreamSource("https://tv.ensonhaber.com/haberglobal/haberglobal.m3u8", StreamType.HLS, "Resmi HLS"),
                StreamSource("https://www.youtube.com/@HaberGlobal/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "bloomberght",
            number = 19,
            name = "Bloomberg HT",
            category = "Haber",
            logoUrl = "$LOGO_CDN/bloomberg-ht-tr.png",
            epgId = "BloombergHT.tr",
            sources = listOf(
                StreamSource("https://ciner-live.daioncdn.net/bloomberght/bloomberght.m3u8", StreamType.HLS, "Resmi HLS"),
                StreamSource("https://www.youtube.com/@BloombergHT/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),

        // --- SPOR ---
        Channel(
            id = "trtspor",
            number = 20,
            name = "TRT Spor",
            category = "Spor",
            logoUrl = "$LOGO_CDN/trt-spor-tr.png",
            epgId = "TRTSpor.tr",
            sources = listOf(
                StreamSource("https://tv-trtspor1.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT Resmi HLS"),
                StreamSource("https://www.youtube.com/@trtspor/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            ),
            isFavorite = true
        ),
        Channel(
            id = "trtspor2",
            number = 21,
            name = "TRT Spor Yıldız",
            category = "Spor",
            logoUrl = "$LOGO_CDN/trt-spor-yildiz-tr.png",
            epgId = "TRTSporYildiz.tr",
            sources = listOf(
                StreamSource("https://tv-trtspor2.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT Resmi HLS")
            )
        ),
        Channel(
            id = "aspor",
            number = 22,
            name = "A Spor",
            category = "Spor",
            logoUrl = "$LOGO_CDN/a-spor-tr.png",
            epgId = "ASpor.tr",
            sources = listOf(
                StreamSource("https://www.youtube.com/@aspor/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),

        // --- BELGESEL ---
        Channel(
            id = "trtbelgesel",
            number = 23,
            name = "TRT Belgesel",
            category = "Belgesel",
            logoUrl = "$LOGO_CDN/trt-belgesel-tr.png",
            epgId = "TRTBelgesel.tr",
            sources = listOf(
                StreamSource("https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT Resmi HLS"),
                StreamSource("https://www.youtube.com/@trtbelgesel/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "trtavaz",
            number = 24,
            name = "TRT Avaz",
            category = "Belgesel",
            logoUrl = "$LOGO_CDN/trt-avaz-tr.png",
            epgId = "TRTAvaz.tr",
            sources = listOf(
                StreamSource("https://tv-trtavaz.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT Resmi HLS")
            )
        ),

        // --- ÇOCUK ---
        Channel(
            id = "trtcocuk",
            number = 25,
            name = "TRT Çocuk",
            category = "Çocuk",
            logoUrl = "$LOGO_CDN/trt-cocuk-tr.png",
            epgId = "TRTCocuk.tr",
            sources = listOf(
                StreamSource("https://tv-trtcocuk.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT Resmi HLS"),
                StreamSource("https://www.youtube.com/@trtcocuk/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        ),
        Channel(
            id = "minikago",
            number = 26,
            name = "Minika GO",
            category = "Çocuk",
            logoUrl = "$LOGO_CDN/minika-go-tr.png",
            epgId = "MinikaGO.tr",
            sources = listOf(
                StreamSource("https://www.youtube.com/@minikago/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        )
    )

    val logosById: Map<String, String> = list.associate { it.id to it.logoUrl }
}
