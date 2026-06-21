package com.example.wordreview.domain.model

enum class Rating(val wireName: String) {
    AGAIN("again"),
    HARD("hard"),
    GOOD("good"),
    EASY("easy");

    companion object {
        fun fromWire(value: String?): Rating =
            entries.firstOrNull { it.wireName.equals(value, ignoreCase = true) }
                ?: GOOD
    }
}
