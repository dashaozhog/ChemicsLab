package com.example.chemicslab

import android.app.Application
import com.example.chemicslab.di.AppContainer

class App : Application() {
    val container by lazy { AppContainer() }
}
