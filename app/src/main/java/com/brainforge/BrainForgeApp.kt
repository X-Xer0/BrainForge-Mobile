package com.brainforge

import android.app.Application
import androidx.room.Room
import com.brainforge.data.BrainForgeRepository
import com.brainforge.data.RoomBrainForgeRepository
import com.brainforge.data.createReminderChannel
import com.brainforge.data.db.BrainForgeDb

class BrainForgeApp : Application() {

    private val db: BrainForgeDb by lazy {
        Room.databaseBuilder(this, BrainForgeDb::class.java, "brainforge.db")
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()
    }

    val repository: BrainForgeRepository by lazy { RoomBrainForgeRepository(this, db) }

    override fun onCreate() {
        super.onCreate()
        createReminderChannel(this)
    }
}
