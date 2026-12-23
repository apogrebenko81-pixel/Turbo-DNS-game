package com.pingdns.app

data class DnsProvider(
    val id: String,
    val name: String,
    val primary: String,
    val secondary: String,
    val note: String
)

object DnsCatalog {
    const val DEFAULT_GAME_DOMAIN = "counterflame.com"

    val GAME_DOMAINS = listOf(
        "CounterFlame" to "counterflame.com",
        "PUBG Mobile" to "www.pubgmobile.com",
        "Brawl Stars" to "supercell.com",
        "CoD Mobile" to "www.callofduty.com",
        "Mobile Legends" to "m.mobilelegends.com",
        "Genshin Impact" to "genshin.hoyoverse.com",
        "Free Fire" to "ff.garena.com",
    )

    val PROVIDERS = listOf(
        DnsProvider("cloudflare", "Cloudflare", "1.1.1.1", "1.0.0.1", "Быстрая anycast-сеть без фильтров"),
        DnsProvider("cloudflare-sec", "Cloudflare Security", "1.1.1.2", "1.0.0.2", "Скорость Cloudflare + защита от угроз"),
        DnsProvider("google", "Google Public DNS", "8.8.8.8", "8.8.4.4", "Стабильный и с поддержкой EDNS"),
        DnsProvider("quad9", "Quad9", "9.9.9.9", "149.112.112.112", "Приватность и защита от фишинга"),
        DnsProvider("adguard", "AdGuard DNS", "94.140.14.14", "94.140.15.15", "Блокировка рекламы в играх"),
        DnsProvider("adguard-unfiltered", "AdGuard Без фильтров", "94.140.14.140", "94.140.14.141", "Чистый DNS без фильтрации"),
        DnsProvider("controld", "Control D", "76.76.2.0", "76.76.10.0", "Быстрая альтернатива без логов"),
        DnsProvider("opendns", "OpenDNS Home", "208.67.222.222", "208.67.220.220", "Отказоустойчивый DNS от Cisco"),
        DnsProvider("mullvad", "Mullvad DNS", "194.242.2.2", "194.242.2.3", "Строго без логов"),
        DnsProvider("yandex", "Яндекс DNS", "77.88.8.8", "77.88.8.1", "Низкий пинг в РФ и СНГ"),
    )
}
