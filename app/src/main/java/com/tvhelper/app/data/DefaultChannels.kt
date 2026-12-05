package com.tvhelper.app.data

import com.tvhelper.app.model.Channel
import com.tvhelper.app.model.StreamSource
import com.tvhelper.app.model.StreamType

/**
 * Curated list of legal, free-to-air Turkish television channels.
 * Primary source is always a direct YouTube-free 1080p/1440p/720p HLS (.m3u8) stream;
 * official YouTube Live is kept as a secondary/backup source (resolved to native HLS when live).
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
            logoUrl = "$LOGO_CDN/trt-1-hd-tr.png",
            epgId = "TRT1.tr",
            sources = listOf(
                StreamSource("https://tv-trt1.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT 1440p HLS"),
                StreamSource("https://www.youtube.com/@trt1/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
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
                StreamSource("https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/atv/atv.m3u8", StreamType.HLS, "Resmi HLS"),
                StreamSource("https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/atv/atv_1080p.m3u8", StreamType.HLS, "1080p Yedek")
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
                StreamSource("https://demiroren.daioncdn.net/kanald/kanald.m3u8?app=kanald_web&ce=3", StreamType.HLS, "1080p HLS"),
                StreamSource("https://www.youtube.com/@kanald/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            ),
            isFavorite = true
        ),
        Channel(
            id = "showtv",
            number = 4,
            name = "Show TV",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/show-tr.png",
            epgId = "ShowTV.tr",
            sources = listOf(
                StreamSource("https://ciner.daioncdn.net/showtv/showtv.m3u8?ce=3&app=4bc856ef-4c68-4a94-bc87-37dfaaa66558", StreamType.HLS, "Resmi 1080p HLS"),
                StreamSource("https://www.youtube.com/@showtv/live", StreamType.YOUTUBE_LIVE, "YouTube 1080p")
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
                StreamSource("https://dogus.daioncdn.net/startv/startv_720p.m3u8?app=a20ac41e-bdc3-4aa1-934d-26b484480ac9&ce=3&sid=8l4w3lst4co5", StreamType.HLS, "720p HLS"),
                StreamSource("https://www.youtube.com/@startv/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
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
                StreamSource("https://nowtv.daioncdn.net/nowtv/nowtv.m3u8?ce=3&app=65fa8997-2b2f-4529-85ea-84318628a608&st=SY3AP1vtKEP2WIyEGPK4Rg&e=1796499264", StreamType.HLS, "Resmi 1080p HLS"),
                StreamSource("https://uycyyuuzyh.turknet.ercdn.net/nphindgytw/nowtv/nowtv_720p.m3u8", StreamType.HLS, "720p Yedek")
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
                StreamSource("https://tv8.daioncdn.net/tv8/tv8.m3u8?app=7ddc255a-ef47-4e81-ab14-c0e5f2949788&ce=3", StreamType.HLS, "1080p HLS"),
                StreamSource("https://www.youtube.com/@tv8/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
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
                StreamSource("https://livetv.radyotvonline.net/kanal7live/kanal7avr/playlist.m3u8", StreamType.HLS, "720p HLS"),
                StreamSource("https://www.youtube.com/@kanal7/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            )
        ),
        Channel(
            id = "a2tv",
            number = 9,
            name = "A2 TV",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/a2-tr.png",
            epgId = "A2TV.tr",
            sources = listOf(
                StreamSource("https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/a2tv/a2tv.m3u8", StreamType.HLS, "1080p HLS")
            )
        ),
        Channel(
            id = "cnbce",
            number = 10,
            name = "CNBC-e",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/cnbc-e-tr.png",
            epgId = "CNBCe.tr",
            sources = listOf(
                StreamSource("https://hnpsechtsc.turknet.ercdn.net/xpnvudnlsv/cnbc-e/cnbc-e.m3u8", StreamType.HLS, "1080p HLS")
            )
        ),
        Channel(
            id = "trt2",
            number = 11,
            name = "TRT 2",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/trt-2-tr.png",
            epgId = "TRT2.tr",
            sources = listOf(
                StreamSource("https://tv-trt2.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT HLS"),
                StreamSource("https://www.youtube.com/@trt2/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            )
        ),
        Channel(
            id = "tlc",
            number = 12,
            name = "TLC",
            category = "Ulusal",
            logoUrl = "https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/united-kingdom/tlc-uk.png",
            epgId = "TLC.tr",
            sources = listOf(
                StreamSource("https://dogus.daioncdn.net/tlc/tlc.m3u8?ce=3&app=1aca0aa1-06e3-41ff-a8e5-38d7df475469", StreamType.HLS, "Resmi HLS")
            )
        ),
        Channel(
            id = "dmax",
            number = 13,
            name = "DMAX",
            category = "Ulusal",
            logoUrl = "https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/united-kingdom/dmax-uk.png",
            epgId = "DMAX.tr",
            sources = listOf(
                StreamSource("https://dogus.daioncdn.net/dmax/dmax.m3u8?ce=3&app=5a02c599-d17e-4982-9b04-090934d51af7", StreamType.HLS, "Resmi HLS")
            )
        ),
        Channel(
            id = "tv85",
            number = 14,
            name = "TV 8.5",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/tv85-tr.png",
            epgId = "TV85.tr",
            sources = listOf(
                StreamSource("https://tv8.daioncdn.net/tv8bucuk/tv8bucuk.m3u8?app=tv8bucuk_web&ce=3", StreamType.HLS, "Resmi HLS")
            )
        ),
        Channel(
            id = "tv360",
            number = 15,
            name = "360",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/360-tr.png",
            epgId = "360.tr",
            sources = listOf(
                StreamSource("https://360tv-live.lg.mncdn.com/tv360_turkmedya/live.m3u8", StreamType.HLS, "Resmi HLS")
            )
        ),
        Channel(
            id = "beyaztv",
            number = 16,
            name = "Beyaz TV",
            category = "Ulusal",
            logoUrl = "$LOGO_CDN/beyaz-tv-tr.png",
            epgId = "BeyazTV.tr",
            sources = listOf(
                StreamSource("https://mn-nl.mncdn.com/blutv_beyaztv2/live.m3u8", StreamType.HLS, "HLS"),
                StreamSource("https://www.youtube.com/@beyaztv/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            )
        ),

        // --- HABER ---
        Channel(
            id = "trthaber",
            number = 13,
            name = "TRT Haber",
            category = "Haber",
            logoUrl = "$LOGO_CDN/trt-haber-tr.png",
            epgId = "TRTHaber.tr",
            sources = listOf(
                StreamSource("https://tv-trthaber.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT HLS"),
                StreamSource("https://www.youtube.com/@trthaber/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            ),
            isFavorite = true
        ),
        Channel(
            id = "ntv",
            number = 14,
            name = "NTV",
            category = "Haber",
            logoUrl = "$LOGO_CDN/ntv-tr.png",
            epgId = "NTV.tr",
            sources = listOf(
                StreamSource("https://dogus.daioncdn.net/ntv/ntv.m3u8?app=ntv_web", StreamType.HLS, "1080p HLS"),
                StreamSource("https://www.youtube.com/@NTV/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            )
        ),
        Channel(
            id = "haberturk",
            number = 15,
            name = "Habertürk",
            category = "Haber",
            logoUrl = "$LOGO_CDN/haberturk-tr.png",
            epgId = "HaberturkTV.tr",
            sources = listOf(
                StreamSource("https://tv.ensonhaber.com/haberturk/haberturk.m3u8", StreamType.HLS, "720p HLS"),
                StreamSource("https://www.youtube.com/@HaberturkTV/live", StreamType.YOUTUBE_LIVE, "YouTube HLS Yedek")
            )
        ),
        Channel(
            id = "cnnturk",
            number = 16,
            name = "CNN Türk",
            category = "Haber",
            logoUrl = "$LOGO_CDN/cnn-turk-tr.png",
            epgId = "CNNTurk.tr",
            sources = listOf(
                StreamSource("http://85.117.61.84/cnnturk/index.m3u8", StreamType.HLS, "1080p HLS"),
                StreamSource("https://www.cnnturk.com/canli-yayin", StreamType.WEB_PAGE, "Resmi Web TV"),
                StreamSource("https://www.youtube.com/@cnnturk/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            )
        ),
        Channel(
            id = "ahaber",
            number = 17,
            name = "A Haber",
            category = "Haber",
            logoUrl = "$LOGO_CDN/a-haber-tr.png",
            epgId = "AHaber.tr",
            sources = listOf(
                StreamSource("https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/ahaber/ahaber.m3u8", StreamType.HLS, "1080p HLS"),
                StreamSource("https://www.youtube.com/@ahaber/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            )
        ),
        Channel(
            id = "halktv",
            number = 18,
            name = "Halk TV",
            category = "Haber",
            logoUrl = "$LOGO_CDN/halk-tv-tr.png",
            epgId = "HalkTV.tr",
            sources = listOf(
                StreamSource("https://halktv-live.daioncdn.net/halktv/halktv.m3u8", StreamType.HLS, "1080p HLS"),
                StreamSource("https://www.youtube.com/@halktvcomtr/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            )
        ),
        Channel(
            id = "sozcutv",
            number = 19,
            name = "Sözcü TV",
            category = "Haber",
            logoUrl = "https://i.imgur.com/BxpdvsG.png",
            epgId = "SozcuTV.tr",
            sources = listOf(
                StreamSource("https://raw.githubusercontent.com/yaskar661-lgtm/stream/refs/heads/main/filbox/szchd.m3u8", StreamType.HLS, "1080p HLS"),
                StreamSource("https://www.youtube.com/@sozcutv/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            )
        ),
        Channel(
            id = "haberglobal",
            number = 20,
            name = "Haber Global",
            category = "Haber",
            logoUrl = "$LOGO_CDN/haber-global-tr.png",
            epgId = "HaberGlobal.tr",
            sources = listOf(
                StreamSource("https://www.youtube.com/@HaberGlobal/live", StreamType.YOUTUBE_LIVE, "YouTube 1080p"),
                StreamSource("https://tv.ensonhaber.com/haberglobal/haberglobal.m3u8", StreamType.HLS, "HLS Yedek")
            )
        ),
        Channel(
            id = "tgrthaber",
            number = 21,
            name = "TGRT Haber",
            category = "Haber",
            logoUrl = "$LOGO_CDN/tgrt-haber-tr.png",
            epgId = "TGRTHaber.tr",
            sources = listOf(
                StreamSource("https://canli.tgrthaber.com/tgrt.m3u8", StreamType.HLS, "720p HLS")
            )
        ),
        Channel(
            id = "tv24",
            number = 22,
            name = "24 TV",
            category = "Haber",
            logoUrl = "$LOGO_CDN/24-tr.png",
            epgId = "24TV.tr",
            sources = listOf(
                StreamSource("https://kanal24-live.lg.mncdn.com/kanal24_turkmedya/live.m3u8", StreamType.HLS, "Resmi HLS")
            )
        ),
        Channel(
            id = "bloomberght",
            number = 23,
            name = "Bloomberg HT",
            category = "Haber",
            logoUrl = "$LOGO_CDN/bloomberg-ht-tr.png",
            epgId = "BloombergHT.tr",
            sources = listOf(
                StreamSource("https://www.youtube.com/@BloombergHT/live", StreamType.YOUTUBE_LIVE, "YouTube HLS")
            )
        ),
        Channel(
            id = "tv100",
            number = 24,
            name = "TV100",
            category = "Haber",
            logoUrl = "$LOGO_CDN/tv100-tr.png",
            epgId = "TV100.tr",
            sources = listOf(
                StreamSource("https://www.youtube.com/@tv100/live", StreamType.YOUTUBE_LIVE, "YouTube HLS")
            )
        ),
        Channel(
            id = "ulketv",
            number = 25,
            name = "Ülke TV",
            category = "Haber",
            logoUrl = "$LOGO_CDN/ulke-tv-tr.png",
            epgId = "UlkeTV.tr",
            sources = listOf(
                StreamSource("https://www.youtube.com/@ulketv/live", StreamType.YOUTUBE_LIVE, "YouTube HLS")
            )
        ),
        Channel(
            id = "apara",
            number = 23,
            name = "A Para",
            category = "Haber",
            logoUrl = "$LOGO_CDN/a-para-tr.png",
            epgId = "APara.tr",
            sources = listOf(
                StreamSource("https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/apara/apara.m3u8", StreamType.HLS, "1080p HLS")
            )
        ),

        // --- SPOR ---
        Channel(
            id = "trtspor",
            number = 24,
            name = "TRT Spor",
            category = "Spor",
            logoUrl = "$LOGO_CDN/trt-spor-tr.png",
            epgId = "TRTSpor.tr",
            sources = listOf(
                StreamSource("https://tv-trtspor1.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT HLS"),
                StreamSource("https://corestream.siteyaptim.live/trt-spor/index.m3u8", StreamType.HLS, "HLS Yedek"),
                StreamSource("https://www.youtube.com/@trtspor/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            ),
            isFavorite = true
        ),
        Channel(
            id = "trtspor2",
            number = 25,
            name = "TRT Spor Yıldız",
            category = "Spor",
            logoUrl = "$LOGO_CDN/trt-spor-yildiz-tr.png",
            epgId = "TRTSporYildiz.tr",
            sources = listOf(
                StreamSource("https://trt.daioncdn.net/trtspor-yildiz/master.m3u8?app=web&platform=trtspor", StreamType.HLS, "1440p HLS"),
                StreamSource("https://tv-trtspor2.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT Yedek")
            )
        ),
        Channel(
            id = "aspor",
            number = 26,
            name = "A Spor",
            category = "Spor",
            logoUrl = "$LOGO_CDN/a-spor-tr.png",
            epgId = "ASpor.tr",
            sources = listOf(
                StreamSource("https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/aspor/aspor.m3u8", StreamType.HLS, "1080p HLS"),
                StreamSource("https://www.youtube.com/@aspor/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            )
        ),

        // --- BELGESEL ---
        Channel(
            id = "trtbelgesel",
            number = 27,
            name = "TRT Belgesel",
            category = "Belgesel",
            logoUrl = "$LOGO_CDN/trt-belgesel-tr.png",
            epgId = "TRTBelgesel.tr",
            sources = listOf(
                StreamSource("https://tv-trtbelgesel.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT HLS"),
                StreamSource("https://www.youtube.com/@trtbelgesel/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            )
        ),
        Channel(
            id = "trtavaz",
            number = 28,
            name = "TRT Avaz",
            category = "Belgesel",
            logoUrl = "$LOGO_CDN/trt-avaz-tr.png",
            epgId = "TRTAvaz.tr",
            sources = listOf(
                StreamSource("https://tv-trtavaz.medya.trt.com.tr/master.m3u8", StreamType.HLS, "TRT HLS")
            )
        ),

        // --- ÇOCUK ---
        Channel(
            id = "trtcocuk",
            number = 29,
            name = "TRT Çocuk",
            category = "Çocuk",
            logoUrl = "$LOGO_CDN/trt-cocuk-tr.png",
            epgId = "TRTCocuk.tr",
            sources = listOf(
                StreamSource("https://tv-trtcocuk.medya.trt.com.tr/master.m3u8", StreamType.HLS, "1440p HLS"),
                StreamSource("https://www.youtube.com/@trtcocuk/live", StreamType.YOUTUBE_LIVE, "YouTube Yedek")
            )
        ),
        Channel(
            id = "minikago",
            number = 30,
            name = "Minika GO",
            category = "Çocuk",
            logoUrl = "$LOGO_CDN/minika-go-tr.png",
            epgId = "MinikaGO.tr",
            sources = listOf(
                StreamSource("https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/minikago/minikago.m3u8", StreamType.HLS, "720p HLS")
            )
        ),
        Channel(
            id = "minikacocuk",
            number = 29,
            name = "Minika Çocuk",
            category = "Çocuk",
            logoUrl = "$LOGO_CDN/minika-cocuk-tr.png",
            epgId = "MinikaCocuk.tr",
            sources = listOf(
                StreamSource("https://rnttwmjcin.turknet.ercdn.net/lcpmvefbyo/minikago_cocuk/minikago_cocuk.m3u8", StreamType.HLS, "720p HLS")
            )
        ),

        // --- MÜZİK ---
        Channel(
            id = "trtmuzik",
            number = 30,
            name = "TRT Müzik",
            category = "Müzik",
            logoUrl = "$LOGO_CDN/trt-muzik-tr.png",
            epgId = "TRTMuzik.tr",
            sources = listOf(
                StreamSource("https://tv-trtmuzik.medya.trt.com.tr/master.m3u8", StreamType.HLS, "720p HLS")
            )
        ),
        Channel(
            id = "kralpop",
            number = 31,
            name = "Kral Pop TV",
            category = "Müzik",
            logoUrl = "$LOGO_CDN/kral-pop-tr.png",
            epgId = "KralPopTV.tr",
            sources = listOf(
                StreamSource("https://dygedge.radyotvonline.net/kralpop/playlist.m3u8", StreamType.HLS, "Resmi HLS")
            )
        ),
        Channel(
            id = "powerturk",
            number = 32,
            name = "PowerTürk TV",
            category = "Müzik",
            logoUrl = "$LOGO_CDN/powerturk-tr.png",
            epgId = "PowerTurkTV.tr",
            sources = listOf(
                StreamSource("https://live.artidijitalmedya.com/artidijital_powerturktv/powerturktv/playlist.m3u8", StreamType.HLS, "720p HLS")
            )
        )
    )

    val byId: Map<String, Channel> = list.associateBy { it.id }
    val logosById: Map<String, String> = list.associate { it.id to it.logoUrl }
}
