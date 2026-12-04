package com.example.fridgefoodsaver

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.fridgefoodsaver.data.FoodDatabase
import com.example.fridgefoodsaver.data.FoodItem
import com.example.fridgefoodsaver.data.FoodRepository
import com.example.fridgefoodsaver.data.SessionOwnerManager
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AddFoodActivity : AppCompatActivity() {

    private lateinit var etFoodName: EditText
    private lateinit var spCategory: Spinner
    private lateinit var etQuantity: EditText
    private lateinit var spUnit: Spinner
    private lateinit var etExpiryDate: EditText
    private lateinit var etNotes: EditText
    private lateinit var btnSaveFood: Button

    private val sessionOwnerManager by lazy {
        SessionOwnerManager(applicationContext)
    }

    private val foodRepository by lazy {
        val dao = FoodDatabase.getDatabase(applicationContext).foodDao()
        FoodRepository(dao, sessionOwnerManager)
    }

    private val dateFormat = SimpleDateFormat(
        "dd/MM/yyyy",
        Locale.getDefault()
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_food)

        ensureActiveOwnerKey()

        val tvBack = findViewById<View?>(R.id.tvBack)
        val btnBackCard = findViewById<View?>(R.id.btnBackCard)

        etFoodName = findViewById(R.id.etFoodName)
        spCategory = findViewById(R.id.spCategory)
        etQuantity = findViewById(R.id.etQuantity)
        spUnit = findViewById(R.id.spUnit)
        etExpiryDate = findViewById(R.id.etExpiryDate)
        etNotes = findViewById(R.id.etNotes)
        btnSaveFood = findViewById(R.id.btnSaveFood)

        tvBack?.setOnClickListener { finish() }
        btnBackCard?.setOnClickListener { finish() }

        val categories = listOf(
            "Sayuran",
            "Buah-buahan",
            "Daging",
            "Seafood",
            "Susu dan Olahan",
            "Telur",
            "Minuman",
            "Lainnya"
        )

        val categoryAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            categories
        )
        categoryAdapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )
        spCategory.adapter = categoryAdapter

        val units = listOf(
            "buah",
            "kg",
            "gram",
            "liter",
            "ml",
            "ikat",
            "butir",
            "bungkus",
            "pack"
        )

        val unitAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            units
        )
        unitAdapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )
        spUnit.adapter = unitAdapter

        etExpiryDate.isFocusable = false
        etExpiryDate.isClickable = true

        etExpiryDate.setOnClickListener {
            showDatePicker()
        }

        btnSaveFood.setOnClickListener {
            saveFood()
        }
    }

    private fun ensureActiveOwnerKey() {
        if (sessionOwnerManager.getCurrentOwnerKey().isBlank()) {
            val user = FirebaseAuth.getInstance().currentUser
            val fallback = user?.uid?.ifBlank { user.email.orEmpty() }.orEmpty()
            if (fallback.isNotBlank()) {
                sessionOwnerManager.setCurrentOwnerKey(fallback)
            }
        }
    }

    private fun showDatePicker() {
        val calendar = Calendar.getInstance()

        val datePicker = DatePickerDialog(
            this,
            { _, year, month, day ->
                val selectedDate = Calendar.getInstance()
                selectedDate.set(year, month, day)
                etExpiryDate.setText(dateFormat.format(selectedDate.time))
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )

        datePicker.show()
    }

    private fun saveFood() {
        val name = etFoodName.text.toString().trim()
        val category = spCategory.selectedItem?.toString().orEmpty()
        val quantityValue = etQuantity.text.toString().trim()
        val unit = spUnit.selectedItem?.toString().orEmpty()
        val expiryDate = etExpiryDate.text.toString().trim()
        val notes = etNotes.text.toString().trim()

        if (name.isEmpty()) {
            etFoodName.error = "Nama bahan harus diisi"
            etFoodName.requestFocus()
            return
        }

        if (quantityValue.isEmpty()) {
            etQuantity.error = "Jumlah harus diisi"
            etQuantity.requestFocus()
            return
        }

        if (expiryDate.isEmpty()) {
            Toast.makeText(
                this,
                "Pilih tanggal kedaluwarsa",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        ensureActiveOwnerKey()
        val ownerKey = sessionOwnerManager.getCurrentOwnerKey()
        if (ownerKey.isBlank()) {
            Toast.makeText(
                this,
                "Sesi akun tidak ditemukan. Silakan login ulang.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val food = FoodItem(
            ownerKey = ownerKey,
            name = name,
            category = category,
            quantity = "$quantityValue $unit".trim(),
            expiryDate = expiryDate,
            notes = notes
        )

        btnSaveFood.isEnabled = false
        btnSaveFood.text = "Menyimpan..."

        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    foodRepository.addFood(
                        name = food.name,
                        category = food.category,
                        quantity = food.quantity,
                        expiryDate = food.expiryDate,
                        notes = food.notes
                    )
                }

                Toast.makeText(
                    this@AddFoodActivity,
                    "Bahan makanan berhasil disimpan",
                    Toast.LENGTH_SHORT
                ).show()

                finish()
            } catch (e: Exception) {
                btnSaveFood.isEnabled = true
                btnSaveFood.text = "Simpan Bahan Makanan"

                Toast.makeText(
                    this@AddFoodActivity,
                    "Gagal menyimpan: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}