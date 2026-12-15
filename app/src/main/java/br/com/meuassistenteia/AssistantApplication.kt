package br.com.meuassistenteia

import android.app.Application
import androidx.room.Room
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class AssistantApplication : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var vault: SecureVault
        private set

    override fun onCreate() {
        super.onCreate()
        database = Room.databaseBuilder(applicationContext, AppDatabase::class.java, "assistant.db").build()
        vault = SecureVault(applicationContext)
        PDFBoxResourceLoader.init(applicationContext)
    }
}
