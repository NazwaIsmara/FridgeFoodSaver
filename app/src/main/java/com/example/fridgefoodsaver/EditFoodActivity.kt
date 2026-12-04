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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class EditFoodActivity : AppCompatActivity() {

    private var foodId: Int = -1
    private var loadedOwnerKey: String = ""

    private lateinit var etFoodName: EditText
    private lateinit var spCategory: Spinner
    private lateinit var etQuantity: EditText
    private lateinit var spUnit: Spinner
    private lateinit var etExpiryDate: EditText
    private lateinit var etNotes: EditText

    private val sessionOwnerManager by lazy {
        SessionOwnerManager(applicationContext)
    }

    private val foodRepository by lazy {
        val dao = FoodDatabase.getDatabase(applicationContext).foodDao()
        FoodRepository(dao, sessionOwnerManager)
    }

    private val categories = listOf(
        "Sayuran",
        "Buah-buahan",
        "Daging",
        "Seafood",
        "Susu dan Olahan",
        "Telur",
        "Minuman",
        "Lainnya"
    )

    private val units = listOf(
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_food)

        val tvBack = findViewById<View?>(R.id.tvBack)
        val btnBackCard = findViewById<View?>(R.id.btnBackCard)

        etFoodName = findViewById(R.id.etEditFoodName)
        spCategory = findViewById(R.id.spEditCategory)
        etQuantity = findViewById(R.id.etEditQuantity)
        spUnit = findViewById(R.id.spEditUnit)
        etExpiryDate = findViewById(R.id.etEditExpiryDate)
        etNotes = findViewById(R.id.etEditNotes)

        val btnUpdateFood = findViewById<Button>(R.id.btnUpdateFood)

        foodId = intent.getIntExtra("food_id", -1).let { id ->
            if (id != -1) id else intent.getIntExtra("FOOD_ID", -1)
        }

        setupSpinner()

        tvBack?.setOnClickListener { finish() }
        btnBackCard?.setOnClickListener { finish() }

        etExpiryDate.setOnClickListener {
            showDatePicker()
        }

        etExpiryDate.isFocusable = false

        if (foodId == -1) {
            Toast.makeText(
                this,
                "ID makanan tidak ditemukan",
                Toast.LENGTH_SHORT
            ).show()
            finish()
            return
        }

        loadFoodData()

        btnUpdateFood.setOnClickListener {
            updateFood()
        }
    }

    private fun setupSpinner() {
        val categoryAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            categories
        )
        categoryAdapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )
        spCategory.adapter = categoryAdapter

        val unitAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            units
        )
        unitAdapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )
        spUnit.adapter = unitAdapter
    }

    private fun loadFoodData() {
        lifecycleScope.launch {
            val food = withContext(Dispatchers.IO) {
                foodRepository.getFoodDetail(foodId)
            }

            if (food == null) {
                Toast.makeText(
                    this@EditFoodActivity,
                    "Data makanan tidak ditemukan",
                    Toast.LENGTH_SHORT
                ).show()
                finish()
                return@launch
            }

            loadedOwnerKey = food.ownerKey.ifBlank {
                sessionOwnerManager.getCurrentOwnerKey()
            }

            etFoodName.setText(food.name)
            etExpiryDate.setText(food.expiryDate)
            etNotes.setText(food.notes)

            val categoryPosition = categories.indexOf(food.category)
            if (categoryPosition >= 0) {
                spCategory.setSelection(categoryPosition)
            }

            val quantityParts = food.quantity.trim().split(" ", limit = 2)
            etQuantity.setText(quantityParts[0])

            if (quantityParts.size > 1) {
                val unitPosition = units.indexOf(quantityParts[1])
                if (unitPosition >= 0) {
                    spUnit.setSelection(unitPosition)
                }
            }
        }
    }

    private fun showDatePicker() {
        val calendar = Calendar.getInstance()
        val currentDate = etExpiryDate.text.toString()

        try {
            val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
            formatter.isLenient = false
            val parsedDate = formatter.parse(currentDate)
            if (parsedDate != null) {
                calendar.time = parsedDate
            }
        } catch (_: Exception) {
            // Menggunakan tanggal hari ini.
        }

        val dialog = DatePickerDialog(
            this,
            { _, year, month, day ->
                val selectedDate = String.format(
                    Locale.getDefault(),
                    "%02d/%02d/%04d",
                    day,
                    month + 1,
                    year
                )
                etExpiryDate.setText(selectedDate)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        )

        dialog.show()
    }

    private fun updateFood() {
        val name = etFoodName.text.toString().trim()
        val category = spCategory.selectedItem?.toString().orEmpty()
        val quantityValue = etQuantity.text.toString().trim()
        val unit = spUnit.selectedItem?.toString().orEmpty()
        val expiryDate = etExpiryDate.text.toString().trim()
        val notes = etNotes.text.toString().trim()

        if (name.isEmpty()) {
            etFoodName.error = "Nama makanan harus diisi"
            etFoodName.requestFocus()
            return
        }

        if (quantityValue.isEmpty()) {
            etQuantity.error = "Jumlah harus diisi"
            etQuantity.requestFocus()
            return
        }

        val quantityNumber = quantityValue.toDoubleOrNull()
        if (quantityNumber == null || quantityNumber <= 0) {
            etQuantity.error = "Masukkan jumlah yang valid"
            etQuantity.requestFocus()
            return
        }

        if (expiryDate.isEmpty()) {
            etExpiryDate.error = "Tanggal kedaluwarsa harus diisi"
            return
        }

        val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        formatter.isLenient = false

        try {
            formatter.parse(expiryDate)
        } catch (_: Exception) {
            etExpiryDate.error = "Format tanggal tidak valid"
            return
        }

        val ownerKey = loadedOwnerKey.ifBlank {
            sessionOwnerManager.getCurrentOwnerKey()
        }

        val updatedFood = FoodItem(
            id = foodId,
            ownerKey = ownerKey,
            name = name,
            category = category,
            quantity = "$quantityValue $unit".trim(),
            expiryDate = expiryDate,
            notes = notes
        )

        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    foodRepository.updateFood(updatedFood)
                }

                Toast.makeText(
                    this@EditFoodActivity,
                    "Data berhasil diperbarui",
                    Toast.LENGTH_SHORT
                ).show()

                finish()
            } catch (e: Exception) {
                Toast.makeText(
                    this@EditFoodActivity,
                    "Gagal memperbarui: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}