package com.tvhelper.app.data

import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.StreamSource
import com.tvhelper.app.model.StreamType

/**
 * Curated list of legal, free-to-air Turkish television channels.
 * Each channel includes official public HLS streams and/or official YouTube Live
 * channels for automatic failover so playback stays reliable.
 */
object DefaultChannels {

    const val OPEN_TR_M3U_URL = "https://iptv-org.github.io/iptv/countries/tr.m3u"

    val list: List<Channel> = listOf(
        // --- ULUSAL ---
        Channel(
            id = "trt1",
            number = 1,
            name = "TRT 1",
            category = "Ulusal",
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/8/85/TRT_1_logo_%282021-%29.svg/320px-TRT_1_logo_%282021-%29.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/4/45/Atv_logo_2010.svg/320px-Atv_logo_2010.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/c/c8/Kanal_D_logo.svg/320px-Kanal_D_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/f/f1/Show_TV_logo.svg/320px-Show_TV_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/c/c2/Star_TV_logo.svg/320px-Star_TV_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/6/63/NOW_logo_%28Turkey%29.svg/320px-NOW_logo_%28Turkey%29.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/b/be/TV8_logo.svg/320px-TV8_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/8/87/Kanal_7_logo.svg/320px-Kanal_7_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/d/d3/TRT_2_logo_%282019%29.svg/320px-TRT_2_logo_%282019%29.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/c/c8/360_logo.svg/320px-360_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/c/c9/TRT_Haber_logo_%282020%29.svg/320px-TRT_Haber_logo_%282020%29.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b5/NTV_logo.svg/320px-NTV_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/8/8e/Habert%C3%BCrk_TV_logo.svg/320px-Habert%C3%BCrk_TV_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/3/3e/CNN_T%C3%BCrk_logo.svg/320px-CNN_T%C3%BCrk_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/2/22/A_Haber_logo.svg/320px-A_Haber_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/1/12/Halk_TV_logo.svg/320px-Halk_TV_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/c/ce/S%C3%B6zc%C3%BC_TV_logo.svg/320px-S%C3%B6zc%C3%BC_TV_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/5/59/Haber_Global_logo.svg/320px-Haber_Global_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/2/25/Bloomberg_HT_logo.svg/320px-Bloomberg_HT_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/0/02/TRT_Spor_logo_%282021%29.svg/320px-TRT_Spor_logo_%282021%29.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/6/63/TRT_Spor_Y%C4%B1ld%C4%B1z_logo.svg/320px-TRT_Spor_Y%C4%B1ld%C4%B1z_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/e/ea/A_Spor_logo.svg/320px-A_Spor_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/5/59/TRT_Belgesel_logo_%282019%29.svg/320px-TRT_Belgesel_logo_%282019%29.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/a7/TRT_Avaz_logo.svg/320px-TRT_Avaz_logo.svg.png",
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
            logoUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/1/18/TRT_%C3%87ocuk_logo.svg/320px-TRT_%C3%87ocuk_logo.svg.png",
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
            logoUrl = "",
            epgId = "MinikaGO.tr",
            sources = listOf(
                StreamSource("https://www.youtube.com/@minikago/live", StreamType.YOUTUBE_LIVE, "YouTube Resmi Canlı")
            )
        )
    )
}
