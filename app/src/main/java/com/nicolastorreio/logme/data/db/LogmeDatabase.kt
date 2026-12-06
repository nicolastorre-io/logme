package com.nicolastorreio.logme.data.db

import android.content.Context
import androidx.room3.AutoMigration
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import net.zetetic.database.sqlcipher.driver.SQLCipherDriver

@Database(
    entities = [
        NotebookEntity::class,
        VariableEntity::class,
        VariableOptionEntity::class,
        NotebookVariableEntity::class,
        NotationEntity::class,
    ],
    version = 2,
    exportSchema = true,
    // 2: notebook.hidden. Each migration is checked on a database of the version before in MigrationTest.
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class LogmeDatabase : RoomDatabase() {
    abstract fun variableDao(): VariableDao
    abstract fun notebookDao(): NotebookDao
    abstract fun notationDao(): NotationDao

    companion object {
        const val FILE_NAME = "logme.db"

        /**
         * Opens (or creates) the encrypted database. [sqlcipherKey] is a SQLCipher raw key
         * (see [com.nicolastorreio.logme.security.SqlCipherKey]); the driver keeps the array for as long as the database is open.
         */
        fun open(context: Context, sqlcipherKey: ByteArray, fileName: String = FILE_NAME): LogmeDatabase {
            System.loadLibrary("sqlcipher")
            val file = context.getDatabasePath(fileName)
            file.parentFile?.mkdirs()
            return Room.databaseBuilder<LogmeDatabase>(context, file.absolutePath)
                .setDriver(SQLCipherDriver(sqlcipherKey, null, null))
                .build()
        }
    }
}
