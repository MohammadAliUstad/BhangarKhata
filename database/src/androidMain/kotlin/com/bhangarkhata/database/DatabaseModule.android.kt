package com.bhangarkhata.database

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import org.koin.dsl.module

private const val DATABASE_NAME = "bhangar_khata.db"

fun getDatabaseBuilder(context: Context): RoomDatabase.Builder<BhangarDatabase> {
    val dbFile = context.getDatabasePath(DATABASE_NAME)
    return Room.databaseBuilder<BhangarDatabase>(
        context = context,
        name = dbFile.absolutePath,
        factory = { BhangarDatabaseConstructor.initialize() }
    )
}

val platformDatabaseModule = module {
    single<RoomDatabase.Builder<BhangarDatabase>> { getDatabaseBuilder(get()) }
}
