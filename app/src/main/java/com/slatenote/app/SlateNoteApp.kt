package com.slatenote.app

import android.app.Application
import com.slatenote.app.data.NoteRepository
import java.io.File

class SlateNoteApp : Application() {
    lateinit var repository: NoteRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = NoteRepository(File(filesDir, "slatenote"))
    }
}
