package com.cinema.data

data class DownloadProgress(
    val percent  : Int     = 0,
    val done     : Int     = 0,
    val total    : Int     = 0,
    val finished : Boolean = false,
    val merging  : Boolean = false,
    val error    : String? = null,
    val savedAs  : String? = null,
    val playUri  : String? = null,
    val title    : String  = "",
)
