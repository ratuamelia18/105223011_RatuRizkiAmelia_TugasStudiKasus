package com.ratu.dailyjournal

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var dbHelper: LibraryHelper
    private lateinit var journalManager: JournalManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        dbHelper = LibraryHelper(this)
        journalManager = JournalManager(this)

        val tvStats = findViewById<TextView>(R.id.tvStats)
        val tvLaporan = findViewById<TextView>(R.id.tvLaporan)
        val btnPinjam = findViewById<Button>(R.id.btnPinjam)
        val spinnerBuku = findViewById<Spinner>(R.id.spinnerBuku)
        val btnTulisJurnal = findViewById<Button>(R.id.btnTulisJurnal)

        checkUserSession()

        setupSpinner(spinnerBuku)

        btnTulisJurnal.setOnClickListener {
            val intent = Intent(this, WriteActivity::class.java)
            startActivity(intent)
        }

        btnPinjam.setOnClickListener {
            val sharedPref = getSharedPreferences("JournalPrefs", Context.MODE_PRIVATE)
            val currentUserName = sharedPref.getString("user_name", null)

            if (spinnerBuku.selectedItem == null || spinnerBuku.selectedItem.toString() == "Tidak ada buku") {
                Toast.makeText(this, "Daftar buku kosong!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val judulTerpilih = spinnerBuku.selectedItem.toString()

            if (currentUserName != null) {
                val userId = getUserIdByName(currentUserName)
                val bukuId = getBukuIdByJudul(judulTerpilih)

                if (eksekusiPeminjaman(bukuId, userId)) {
                    Toast.makeText(this, "Berhasil Pinjam $judulTerpilih!", Toast.LENGTH_SHORT).show()
                    refreshUI(tvStats, tvLaporan)
                } else {
                    Toast.makeText(this, "Gagal! Stok $judulTerpilih Habis.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        refreshUI(tvStats, tvLaporan)
    }

    override fun onResume() {
        super.onResume()
        val tvStats = findViewById<TextView>(R.id.tvStats)
        val tvLaporan = findViewById<TextView>(R.id.tvLaporan)
        refreshUI(tvStats, tvLaporan)
    }

    private fun checkUserSession() {
        val sharedPref = getSharedPreferences("JournalPrefs", Context.MODE_PRIVATE)
        val savedName = sharedPref.getString("user_name", null)

        if (savedName == null) {
            val builder = AlertDialog.Builder(this)
            builder.setTitle("Input Nama Pengguna")
            val input = EditText(this)
            input.hint = "Masukkan nama Anda"
            builder.setView(input)

            builder.setPositiveButton("Simpan") { _, _ ->
                val name = input.text.toString()
                if (name.isNotEmpty()) {
                    sharedPref.edit().apply {
                        putString("user_name", name)
                        putString("theme", "Light Mode")
                        putBoolean("reminder_on", true)
                        apply()
                    }
                    registerUserToDatabase(name)
                    recreate()
                }
            }
            builder.setCancelable(false)
            builder.show()
        }
    }

    private fun setupSpinner(spinner: Spinner) {
        val daftar = getDaftarBuku()
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, daftar)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter
    }

    private fun refreshUI(tvStats: TextView, tvLaporan: TextView) {
        val db = dbHelper.readableDatabase

        val cStats = db.rawQuery("""
            SELECT (SELECT COUNT(*) FROM buku), 
                   (SELECT COUNT(*) FROM anggota), 
                   (SELECT COUNT(*) FROM peminjaman)
        """, null)

        if (cStats.moveToFirst()) {
            tvStats.text = "Buku: ${cStats.getInt(0)} | Anggota: ${cStats.getInt(1)} | Pinjam: ${cStats.getInt(2)}"
        }
        cStats.close()

        val cLaporan = db.rawQuery("""
            SELECT b.judul, a.nama FROM peminjaman p
            JOIN buku b ON p.buku_id = b.id
            JOIN anggota a ON p.anggota_id = a.id
        """, null)

        var laporanStr = "--- Laporan Peminjaman ---\n"
        while (cLaporan.moveToNext()) {
            laporanStr += "- ${cLaporan.getString(1)} pinjam ${cLaporan.getString(0)}\n"
        }
        if (laporanStr == "--- Laporan Peminjaman ---\n") laporanStr += "Belum ada transaksi.\n"
        tvLaporan.text = laporanStr
        cLaporan.close()

        val tvDaftarJurnal = findViewById<TextView>(R.id.tvDaftarJurnal)
        val listFiles = journalManager.getAllEntries()
        if (listFiles.isEmpty()) {
            tvDaftarJurnal.text = "Belum ada file jurnal tersimpan."
        } else {
            tvDaftarJurnal.text = listFiles.joinToString("\n")
        }
    }


    private fun getDaftarBuku(): List<String> {
        val daftar = mutableListOf<String>()
        val db = dbHelper.readableDatabase
        val cursor = db.rawQuery("SELECT judul FROM buku", null)
        while (cursor.moveToNext()) {
            daftar.add(cursor.getString(0))
        }
        cursor.close()
        if (daftar.isEmpty()) daftar.add("Tidak ada buku")
        return daftar
    }

    private fun getBukuIdByJudul(judul: String): Int {
        val db = dbHelper.readableDatabase
        val cursor = db.rawQuery("SELECT id FROM buku WHERE judul = ?", arrayOf(judul))
        var id = 1
        if (cursor.moveToFirst()) id = cursor.getInt(0)
        cursor.close()
        return id
    }

    private fun registerUserToDatabase(name: String) {
        val db = dbHelper.writableDatabase
        val v = ContentValues().apply {
            put("nama", name)
            put("email", "${name.lowercase().replace(" ", "")}@mail.com")
        }
        db.insert("anggota", null, v)
    }

    private fun getUserIdByName(name: String): Int {
        val db = dbHelper.readableDatabase
        val cursor = db.rawQuery("SELECT id FROM anggota WHERE nama = ?", arrayOf(name))
        var id = 1
        if (cursor.moveToFirst()) id = cursor.getInt(0)
        cursor.close()
        return id
    }

    private fun eksekusiPeminjaman(bukuId: Int, anggotaId: Int): Boolean {
        val db = dbHelper.writableDatabase
        db.beginTransaction()
        return try {
            val cursor = db.rawQuery("SELECT stok FROM buku WHERE id = ?", arrayOf(bukuId.toString()))
            var stok = 0
            if (cursor.moveToFirst()) stok = cursor.getInt(0)
            cursor.close()

            if (stok > 0) {
                val v = ContentValues().apply {
                    put("buku_id", bukuId)
                    put("anggota_id", anggotaId)
                }
                db.insert("peminjaman", null, v)
                db.execSQL("UPDATE buku SET stok = stok - 1 WHERE id = ?", arrayOf(bukuId))
                db.setTransactionSuccessful()
                true
            } else false
        } catch (e: Exception) { false } finally { db.endTransaction() }
    }
}