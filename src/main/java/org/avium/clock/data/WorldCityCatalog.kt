/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.data

object WorldCityCatalog {

    val allCities: List<WorldCity> = listOf(
        // East & Southeast Asia
        WorldCity("beijing", "Beijing", "China", "Asia/Shanghai", "北京", "中国", "beijing bj zhongguo"),
        WorldCity("shanghai", "Shanghai", "China", "Asia/Shanghai", "上海", "中国", "shanghai sh zhongguo"),
        WorldCity("hong_kong", "Hong Kong", "China", "Asia/Hong_Kong", "香港", "中国", "xianggang hk zhongguo"),
        WorldCity("taipei", "Taipei", "China (Taiwan)", "Asia/Taipei", "台北", "中国台湾", "taibei taiwan tw zhongguo"),
        WorldCity("tokyo", "Tokyo", "Japan", "Asia/Tokyo", "东京", "日本", "dongjing riben jp"),
        WorldCity("osaka", "Osaka", "Japan", "Asia/Tokyo", "大阪", "日本", "daban riben jp"),
        WorldCity("seoul", "Seoul", "South Korea", "Asia/Seoul", "首尔", "韩国", "shouer hanguo kr"),
        WorldCity("singapore", "Singapore", "Singapore", "Asia/Singapore", "新加坡", "新加坡", "xinjiapo sg"),
        WorldCity("kuala_lumpur", "Kuala Lumpur", "Malaysia", "Asia/Kuala_Lumpur", "吉隆坡", "马来西亚", "jilongpo malaixiya kl my"),
        WorldCity("bangkok", "Bangkok", "Thailand", "Asia/Bangkok", "曼谷", "泰国", "mangu taiguo th"),
        WorldCity("ho_chi_minh", "Ho Chi Minh City", "Vietnam", "Asia/Ho_Chi_Minh", "胡志明市", "越南", "huzhiming yuenan vn"),
        WorldCity("hanoi", "Hanoi", "Vietnam", "Asia/Bangkok", "河内", "越南", "henei yuenan vn"),
        WorldCity("jakarta", "Jakarta", "Indonesia", "Asia/Jakarta", "雅加达", "印度尼西亚", "yajiada yinni id"),
        WorldCity("manila", "Manila", "Philippines", "Asia/Manila", "马尼拉", "菲律宾", "manila feilvbin ph"),

        // South & West Asia / Middle East
        WorldCity("new_delhi", "New Delhi", "India", "Asia/Kolkata", "新德里", "印度", "xindeli yindu in"),
        WorldCity("mumbai", "Mumbai", "India", "Asia/Kolkata", "孟买", "印度", "mengmai yindu in"),
        WorldCity("bengaluru", "Bengaluru", "India", "Asia/Kolkata", "班加罗尔", "印度", "banjialuoer bangalore yindu in"),
        WorldCity("dhaka", "Dhaka", "Bangladesh", "Asia/Dhaka", "达卡", "孟加拉国", "daka mengjiala bd"),
        WorldCity("karachi", "Karachi", "Pakistan", "Asia/Karachi", "卡拉奇", "巴基斯坦", "kalaqi bajisitan pk"),
        WorldCity("dubai", "Dubai", "UAE", "Asia/Dubai", "迪拜", "阿联酋", "dibai alianqiu ae"),
        WorldCity("abu_dhabi", "Abu Dhabi", "UAE", "Asia/Dubai", "阿布扎比", "阿联酋", "abuzhabi alianqiu ae"),
        WorldCity("riyadh", "Riyadh", "Saudi Arabia", "Asia/Riyadh", "利雅得", "沙特阿拉伯", "liyade shate sa"),
        WorldCity("doha", "Doha", "Qatar", "Asia/Qatar", "多哈", "卡塔尔", "duoha kataer qa"),
        WorldCity("tehran", "Tehran", "Iran", "Asia/Tehran", "德黑兰", "伊朗", "deheilan yilang ir"),
        WorldCity("tel_aviv", "Tel Aviv", "Israel", "Asia/Jerusalem", "特拉维夫", "以色列", "telaweifu yiselie il"),
        WorldCity("istanbul", "Istanbul", "Turkey", "Europe/Istanbul", "伊斯坦布尔", "土耳其", "yisitanbuer tuerqi tr"),

        // Oceania
        WorldCity("sydney", "Sydney", "Australia", "Australia/Sydney", "悉尼", "澳大利亚", "xini aodaliya aozhou au"),
        WorldCity("melbourne", "Melbourne", "Australia", "Australia/Melbourne", "墨尔本", "澳大利亚", "moerben aodaliya aozhou au"),
        WorldCity("brisbane", "Brisbane", "Australia", "Australia/Brisbane", "布里斯班", "澳大利亚", "bulisiban aodaliya aozhou au"),
        WorldCity("perth", "Perth", "Australia", "Australia/Perth", "珀斯", "澳大利亚", "posi aodaliya aozhou au"),
        WorldCity("auckland", "Auckland", "New Zealand", "Pacific/Auckland", "奥克兰", "新西兰", "aokelan xinxilan nz"),
        WorldCity("honolulu", "Honolulu", "USA", "Pacific/Honolulu", "檀香山", "美国", "tanxiangshan huonululu xiaweiyi meiguo us"),

        // Europe
        WorldCity("london", "London", "United Kingdom", "Europe/London", "伦敦", "英国", "lundun yingguo uk gb"),
        WorldCity("dublin", "Dublin", "Ireland", "Europe/Dublin", "都柏林", "爱尔兰", "dubolin aierlan ie"),
        WorldCity("lisbon", "Lisbon", "Portugal", "Europe/Lisbon", "里斯本", "葡萄牙", "lisiben putaoya pt"),
        WorldCity("reykjavik", "Reykjavik", "Iceland", "Atlantic/Reykjavik", "雷克雅未克", "冰岛", "leikeyaweike bingdao is"),
        WorldCity("paris", "Paris", "France", "Europe/Paris", "巴黎", "法国", "bali faguo fr"),
        WorldCity("madrid", "Madrid", "Spain", "Europe/Madrid", "马德里", "西班牙", "madeli xibanya es"),
        WorldCity("berlin", "Berlin", "Germany", "Europe/Berlin", "柏林", "德国", "bolin deguo de"),
        WorldCity("munich", "Munich", "Germany", "Europe/Berlin", "慕尼黑", "德国", "munihei deguo de"),
        WorldCity("amsterdam", "Amsterdam", "Netherlands", "Europe/Amsterdam", "阿姆斯特丹", "荷兰", "amusitedan helan nl"),
        WorldCity("brussels", "Brussels", "Belgium", "Europe/Brussels", "布鲁塞尔", "比利时", "bulusaier bilishi be"),
        WorldCity("zurich", "Zurich", "Switzerland", "Europe/Zurich", "苏黎世", "瑞士", "sulishi ruishi ch"),
        WorldCity("rome", "Rome", "Italy", "Europe/Rome", "罗马", "意大利", "luoma yidali it"),
        WorldCity("milan", "Milan", "Italy", "Europe/Rome", "米兰", "意大利", "milan yidali it"),
        WorldCity("vienna", "Vienna", "Austria", "Europe/Vienna", "维也纳", "奥地利", "weiyena aodili at"),
        WorldCity("prague", "Prague", "Czechia", "Europe/Prague", "布拉格", "捷克", "bulage jieke cz"),
        WorldCity("warsaw", "Warsaw", "Poland", "Europe/Warsaw", "华沙", "波兰", "huasha bolan pl"),
        WorldCity("stockholm", "Stockholm", "Sweden", "Europe/Stockholm", "斯德哥尔摩", "瑞典", "sidegeermo ruidian se"),
        WorldCity("oslo", "Oslo", "Norway", "Europe/Oslo", "奥斯陆", "挪威", "aosilu nuowei no"),
        WorldCity("copenhagen", "Copenhagen", "Denmark", "Europe/Copenhagen", "哥本哈根", "丹麦", "gebenhagen danmai dk"),
        WorldCity("helsinki", "Helsinki", "Finland", "Europe/Helsinki", "赫尔辛基", "芬兰", "heerxinji fenlan fi"),
        WorldCity("athens", "Athens", "Greece", "Europe/Athens", "雅典", "希腊", "yadian xila gr"),
        WorldCity("moscow", "Moscow", "Russia", "Europe/Moscow", "莫斯科", "俄罗斯", "mosike eluosi ru"),

        // Africa
        WorldCity("cairo", "Cairo", "Egypt", "Africa/Cairo", "开罗", "埃及", "kailuo aiji eg"),
        WorldCity("johannesburg", "Johannesburg", "South Africa", "Africa/Johannesburg", "约翰内斯堡", "南非", "yuehanneisibao nanfei za"),
        WorldCity("cape_town", "Cape Town", "South Africa", "Africa/Johannesburg", "开普敦", "南非", "kaipudun nanfei za"),
        WorldCity("nairobi", "Nairobi", "Kenya", "Africa/Nairobi", "内罗毕", "肯尼亚", "neiluobi kenniya ke"),
        WorldCity("lagos", "Lagos", "Nigeria", "Africa/Lagos", "拉各斯", "尼日利亚", "lagesi niriliya ng"),
        WorldCity("casablanca", "Casablanca", "Morocco", "Africa/Casablanca", "卡萨布兰卡", "摩洛哥", "kasabulanka moluoge ma"),

        // North & South America
        WorldCity("new_york", "New York", "USA", "America/New_York", "纽约", "美国", "niuyue meiguo nyc ny us"),
        WorldCity("boston", "Boston", "USA", "America/New_York", "波士顿", "美国", "boshidun meiguo us"),
        WorldCity("washington_dc", "Washington, D.C.", "USA", "America/New_York", "华盛顿", "美国", "huashengdun meiguo dc us"),
        WorldCity("miami", "Miami", "USA", "America/New_York", "迈阿密", "美国", "maiami meiguo us"),
        WorldCity("toronto", "Toronto", "Canada", "America/Toronto", "多伦多", "加拿大", "duolunduo jianada ca"),
        WorldCity("montreal", "Montreal", "Canada", "America/Toronto", "蒙特利尔", "加拿大", "mengtelier jianada ca"),
        WorldCity("chicago", "Chicago", "USA", "America/Chicago", "芝加哥", "美国", "zhijiage meiguo us"),
        WorldCity("houston", "Houston", "USA", "America/Chicago", "休斯敦", "美国", "xiusidun meiguo us"),
        WorldCity("mexico_city", "Mexico City", "Mexico", "America/Mexico_City", "墨西哥城", "墨西哥", "moxige mx"),
        WorldCity("denver", "Denver", "USA", "America/Denver", "丹佛", "美国", "danfo meiguo us"),
        WorldCity("phoenix", "Phoenix", "USA", "America/Phoenix", "菲尼克斯", "美国", "feinikesi fenghuangcheng meiguo us"),
        WorldCity("los_angeles", "Los Angeles", "USA", "America/Los_Angeles", "洛杉矶", "美国", "luoshanji meiguo la us"),
        WorldCity("san_francisco", "San Francisco", "USA", "America/Los_Angeles", "旧金山", "美国", "jiujinshan sanfanshi meiguo sf us"),
        WorldCity("seattle", "Seattle", "USA", "America/Los_Angeles", "西雅图", "美国", "xiyatu meiguo us"),
        WorldCity("vancouver", "Vancouver", "Canada", "America/Vancouver", "温哥华", "加拿大", "wengehua jianada ca"),
        WorldCity("anchorage", "Anchorage", "USA", "America/Anchorage", "安克雷奇", "美国", "ankeleiqi alaska meiguo us"),
        WorldCity("sao_paulo", "Sao Paulo", "Brazil", "America/Sao_Paulo", "圣保罗", "巴西", "shengbaoluo baxi br"),
        WorldCity("buenos_aires", "Buenos Aires", "Argentina", "America/Argentina/Buenos_Aires", "布宜诺斯艾利斯", "阿根廷", "buyinuosiailisi agenting ar"),
        WorldCity("santiago", "Santiago", "Chile", "America/Santiago", "圣地亚哥", "智利", "shengdiyage zhili cl"),
        WorldCity("bogota", "Bogota", "Colombia", "America/Bogota", "波哥大", "哥伦比亚", "bogeda gelunbiya co"),
        WorldCity("lima", "Lima", "Peru", "America/Lima", "利马", "秘鲁", "lima milu pe"),
    )

    private val byId: Map<String, WorldCity> = allCities.associateBy { it.id }

    fun findById(id: String): WorldCity? = byId[id]

    fun search(query: String): List<WorldCity> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return allCities
        val lower = trimmed.lowercase()
        return allCities.filter { city ->
            city.name.lowercase().contains(lower) ||
                city.country.lowercase().contains(lower) ||
                city.zhName.lowercase().contains(lower) ||
                city.zhCountry.lowercase().contains(lower) ||
                city.zoneId.lowercase().contains(lower) ||
                city.searchAliases.lowercase().contains(lower)
        }
    }
}
