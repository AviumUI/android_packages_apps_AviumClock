/*
 * Copyright (C) 2026 The AviumUI Project
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package org.avium.clock.data

object WorldCityCatalog {

    val allCities: List<WorldCity> = listOf(
        // East & Southeast Asia
        WorldCity("beijing", "Beijing", "China", "Asia/Shanghai"),
        WorldCity("shanghai", "Shanghai", "China", "Asia/Shanghai"),
        WorldCity("hong_kong", "Hong Kong", "China", "Asia/Hong_Kong"),
        WorldCity("taipei", "Taipei", "Taiwan", "Asia/Taipei"),
        WorldCity("tokyo", "Tokyo", "Japan", "Asia/Tokyo"),
        WorldCity("osaka", "Osaka", "Japan", "Asia/Tokyo"),
        WorldCity("seoul", "Seoul", "South Korea", "Asia/Seoul"),
        WorldCity("singapore", "Singapore", "Singapore", "Asia/Singapore"),
        WorldCity("kuala_lumpur", "Kuala Lumpur", "Malaysia", "Asia/Kuala_Lumpur"),
        WorldCity("bangkok", "Bangkok", "Thailand", "Asia/Bangkok"),
        WorldCity("ho_chi_minh", "Ho Chi Minh City", "Vietnam", "Asia/Ho_Chi_Minh"),
        WorldCity("hanoi", "Hanoi", "Vietnam", "Asia/Bangkok"),
        WorldCity("jakarta", "Jakarta", "Indonesia", "Asia/Jakarta"),
        WorldCity("manila", "Manila", "Philippines", "Asia/Manila"),

        // South & West Asia / Middle East
        WorldCity("new_delhi", "New Delhi", "India", "Asia/Kolkata"),
        WorldCity("mumbai", "Mumbai", "India", "Asia/Kolkata"),
        WorldCity("bengaluru", "Bengaluru", "India", "Asia/Kolkata"),
        WorldCity("dhaka", "Dhaka", "Bangladesh", "Asia/Dhaka"),
        WorldCity("karachi", "Karachi", "Pakistan", "Asia/Karachi"),
        WorldCity("dubai", "Dubai", "UAE", "Asia/Dubai"),
        WorldCity("abu_dhabi", "Abu Dhabi", "UAE", "Asia/Dubai"),
        WorldCity("riyadh", "Riyadh", "Saudi Arabia", "Asia/Riyadh"),
        WorldCity("doha", "Doha", "Qatar", "Asia/Qatar"),
        WorldCity("tehran", "Tehran", "Iran", "Asia/Tehran"),
        WorldCity("tel_aviv", "Tel Aviv", "Israel", "Asia/Jerusalem"),
        WorldCity("istanbul", "Istanbul", "Turkey", "Europe/Istanbul"),

        // Oceania
        WorldCity("sydney", "Sydney", "Australia", "Australia/Sydney"),
        WorldCity("melbourne", "Melbourne", "Australia", "Australia/Melbourne"),
        WorldCity("brisbane", "Brisbane", "Australia", "Australia/Brisbane"),
        WorldCity("perth", "Perth", "Australia", "Australia/Perth"),
        WorldCity("auckland", "Auckland", "New Zealand", "Pacific/Auckland"),
        WorldCity("honolulu", "Honolulu", "USA", "Pacific/Honolulu"),

        // Europe
        WorldCity("london", "London", "United Kingdom", "Europe/London"),
        WorldCity("dublin", "Dublin", "Ireland", "Europe/Dublin"),
        WorldCity("lisbon", "Lisbon", "Portugal", "Europe/Lisbon"),
        WorldCity("reykjavik", "Reykjavik", "Iceland", "Atlantic/Reykjavik"),
        WorldCity("paris", "Paris", "France", "Europe/Paris"),
        WorldCity("madrid", "Madrid", "Spain", "Europe/Madrid"),
        WorldCity("berlin", "Berlin", "Germany", "Europe/Berlin"),
        WorldCity("munich", "Munich", "Germany", "Europe/Berlin"),
        WorldCity("amsterdam", "Amsterdam", "Netherlands", "Europe/Amsterdam"),
        WorldCity("brussels", "Brussels", "Belgium", "Europe/Brussels"),
        WorldCity("zurich", "Zurich", "Switzerland", "Europe/Zurich"),
        WorldCity("rome", "Rome", "Italy", "Europe/Rome"),
        WorldCity("milan", "Milan", "Italy", "Europe/Rome"),
        WorldCity("vienna", "Vienna", "Austria", "Europe/Vienna"),
        WorldCity("prague", "Prague", "Czechia", "Europe/Prague"),
        WorldCity("warsaw", "Warsaw", "Poland", "Europe/Warsaw"),
        WorldCity("stockholm", "Stockholm", "Sweden", "Europe/Stockholm"),
        WorldCity("oslo", "Oslo", "Norway", "Europe/Oslo"),
        WorldCity("copenhagen", "Copenhagen", "Denmark", "Europe/Copenhagen"),
        WorldCity("helsinki", "Helsinki", "Finland", "Europe/Helsinki"),
        WorldCity("athens", "Athens", "Greece", "Europe/Athens"),
        WorldCity("moscow", "Moscow", "Russia", "Europe/Moscow"),

        // Africa
        WorldCity("cairo", "Cairo", "Egypt", "Africa/Cairo"),
        WorldCity("johannesburg", "Johannesburg", "South Africa", "Africa/Johannesburg"),
        WorldCity("cape_town", "Cape Town", "South Africa", "Africa/Johannesburg"),
        WorldCity("nairobi", "Nairobi", "Kenya", "Africa/Nairobi"),
        WorldCity("lagos", "Lagos", "Nigeria", "Africa/Lagos"),
        WorldCity("casablanca", "Casablanca", "Morocco", "Africa/Casablanca"),

        // North & South America
        WorldCity("new_york", "New York", "USA", "America/New_York"),
        WorldCity("boston", "Boston", "USA", "America/New_York"),
        WorldCity("washington_dc", "Washington, D.C.", "USA", "America/New_York"),
        WorldCity("miami", "Miami", "USA", "America/New_York"),
        WorldCity("toronto", "Toronto", "Canada", "America/Toronto"),
        WorldCity("montreal", "Montreal", "Canada", "America/Toronto"),
        WorldCity("chicago", "Chicago", "USA", "America/Chicago"),
        WorldCity("houston", "Houston", "USA", "America/Chicago"),
        WorldCity("mexico_city", "Mexico City", "Mexico", "America/Mexico_City"),
        WorldCity("denver", "Denver", "USA", "America/Denver"),
        WorldCity("phoenix", "Phoenix", "USA", "America/Phoenix"),
        WorldCity("los_angeles", "Los Angeles", "USA", "America/Los_Angeles"),
        WorldCity("san_francisco", "San Francisco", "USA", "America/Los_Angeles"),
        WorldCity("seattle", "Seattle", "USA", "America/Los_Angeles"),
        WorldCity("vancouver", "Vancouver", "Canada", "America/Vancouver"),
        WorldCity("anchorage", "Anchorage", "USA", "America/Anchorage"),
        WorldCity("sao_paulo", "Sao Paulo", "Brazil", "America/Sao_Paulo"),
        WorldCity("buenos_aires", "Buenos Aires", "Argentina", "America/Argentina/Buenos_Aires"),
        WorldCity("santiago", "Santiago", "Chile", "America/Santiago"),
        WorldCity("bogota", "Bogota", "Colombia", "America/Bogota"),
        WorldCity("lima", "Lima", "Peru", "America/Lima"),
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
                city.zoneId.lowercase().contains(lower)
        }
    }
}
