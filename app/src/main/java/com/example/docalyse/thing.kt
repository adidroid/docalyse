package com.example.docalyse

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp

class DocAlyseApp : Application() {

    override fun onCreate() {
        super.onCreate()

        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(this)
    }
}
