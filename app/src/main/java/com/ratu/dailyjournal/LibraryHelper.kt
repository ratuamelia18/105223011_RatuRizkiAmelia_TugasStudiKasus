package com.ratu.dailyjournal

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class LibraryHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "library.db"
        private const val DATABASE_VERSION = 1

        const val TABLE_BUKU = "buku"
        const val TABLE_ANGGOTA = "anggota"
        const val TABLE_PEMINJAMAN = "peminjaman"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE $TABLE_BUKU (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                judul TEXT,
                pengarang TEXT,
                stok INTEGER
            )
        """)

        db.execSQL("""
            CREATE TABLE $TABLE_ANGGOTA (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                nama TEXT,
                email TEXT
            )
        """)

        db.execSQL("""
            CREATE TABLE $TABLE_PEMINJAMAN (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                buku_id INTEGER,
                anggota_id INTEGER,
                status TEXT DEFAULT 'dipinjam',
                FOREIGN KEY(buku_id) REFERENCES $TABLE_BUKU(id),
                FOREIGN KEY(anggota_id) REFERENCES $TABLE_ANGGOTA(id)
            )
        """)

        db.execSQL("INSERT INTO buku (judul, pengarang, stok) VALUES ('Kotlin Expert', 'Ratu', 5)")
        db.execSQL("INSERT INTO buku (judul, pengarang, stok) VALUES ('Belajar Android', 'Dina', 3)")
        db.execSQL("INSERT INTO buku (judul, pengarang, stok) VALUES ('Python Data Science', 'Revin', 10)")
        db.execSQL("INSERT INTO buku (judul, pengarang, stok) VALUES ('Dasar Networking', 'Rayend', 2)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_BUKU")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_ANGGOTA")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PEMINJAMAN")
        onCreate(db)
    }
}