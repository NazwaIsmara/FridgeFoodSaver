package com.example.fridgefoodsaver

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.fridgefoodsaver.data.SessionOwnerManager
import com.example.fridgefoodsaver.notification.NotificationScheduler
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import java.io.File
import java.io.FileOutputStream

class ProfileActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var sessionOwnerManager: SessionOwnerManager
    private lateinit var switchReminder: Switch
    private lateinit var tvReminderStatus: TextView
    private lateinit var ivProfileAvatar: MaterialCardView
    private var ivProfilePhoto: ImageView? = null
    private var pendingCameraUri: Uri? = null

    private val preferences by lazy {
        getSharedPreferences("fridge_settings", MODE_PRIVATE)
    }

    private val photoPrefs by lazy {
        getSharedPreferences("fridge_profile_photos", MODE_PRIVATE)
    }

    private val galleryLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                saveAndDisplayProfileUri(uri)
            }
        }

    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val capturedUri = pendingCameraUri
            pendingCameraUri = null
            if (success && capturedUri != null) {
                saveAndDisplayProfileUri(capturedUri)
            }
        }

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                launchCameraInternal()
            } else {
                Toast.makeText(
                    this,
                    "Izin kamera diperlukan untuk mengambil foto profil.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        auth = FirebaseAuth.getInstance()
        sessionOwnerManager = SessionOwnerManager(this)

        ivProfileAvatar = findViewById(R.id.ivProfileAvatar)
        ivProfilePhoto = findViewById(R.id.ivProfilePhoto)
        if (ivProfilePhoto == null) {
            ivProfilePhoto = ivProfileAvatar.findViewWithTag("profile_photo_view")
        }
        if (ivProfilePhoto == null) {
            val container = findViewById<FrameLayout>(R.id.avatarSilhouetteContainer)
            ivProfilePhoto = ImageView(this).apply {
                tag = "profile_photo_view"
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            if (container != null) {
                container.addView(ivProfilePhoto)
            } else {
                ivProfileAvatar.addView(ivProfilePhoto)
            }
        }

        val tvProfileName = findViewById<TextView>(R.id.tvProfileName)
        val tvProfileEmail = findViewById<TextView>(R.id.tvProfileEmail)
        val tvAccountName = findViewById<TextView>(R.id.tvAccountName)
        val tvAccountEmail = findViewById<TextView>(R.id.tvAccountEmail)

        switchReminder = findViewById(R.id.switchReminder)
        tvReminderStatus = findViewById(R.id.tvReminderStatus)

        val btnLogout = findViewById<Button>(R.id.btnLogout)

        ivProfileAvatar.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor("#C8E6C9"))
            setStroke((2.5f * resources.displayMetrics.density).toInt(), Color.parseColor("#2E6B35"))
        }

        val user = auth.currentUser

        val name = user?.displayName
            ?: user?.email?.substringBefore("@")
            ?: "Pengguna"

        val email = user?.email ?: "-"

        tvProfileName.text = name
        tvProfileEmail.text = email
        tvAccountName.text = name
        tvAccountEmail.text = email

        loadSavedProfilePhoto()

        ivProfileAvatar.setOnClickListener {
            showPhotoSourceDialog()
        }

        switchReminder.isChecked = preferences.getBoolean(
            "reminder_enabled",
            true
        )

        updateReminderStatus(switchReminder.isChecked)

        switchReminder.setOnCheckedChangeListener { _, isChecked ->
            preferences.edit()
                .putBoolean("reminder_enabled", isChecked)
                .apply()

            if (isChecked) {
                NotificationScheduler.scheduleDailyNotification(this)
                Toast.makeText(
                    this,
                    "Pengingat kedaluwarsa diaktifkan",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                NotificationScheduler.cancelDailyNotification(this)
                Toast.makeText(
                    this,
                    "Pengingat kedaluwarsa dinonaktifkan",
                    Toast.LENGTH_SHORT
                ).show()
            }

            updateReminderStatus(isChecked)
        }

        setupBottomNavigation()

        btnLogout.setOnClickListener {
            showLogoutDialog()
        }
    }

    private fun getPhotoStorageKey(): String {
        val activeKey = sessionOwnerManager.getCurrentOwnerKey()
        if (activeKey.isNotBlank()) return "photo_$activeKey"
        val user = auth.currentUser
        val fallback = user?.uid?.ifBlank { user.email.orEmpty() }.orEmpty()
        return if (fallback.isNotBlank()) "photo_$fallback" else "photo_default"
    }

    private fun showPhotoSourceDialog() {
        val hasPhoto = !photoPrefs.getString(getPhotoStorageKey(), null).isNullOrBlank()
        val options = if (hasPhoto) {
            arrayOf("Pilih dari Galeri", "Ambil Foto Kamera", "Hapus Foto Profil")
        } else {
            arrayOf("Pilih dari Galeri", "Ambil Foto Kamera")
        }

        MaterialAlertDialogBuilder(this)
            .setTitle("Ubah Foto Profil")
            .setItems(options) { _, which ->
                when (options[which]) {
                    "Pilih dari Galeri" -> galleryLauncher.launch("image/*")
                    "Ambil Foto Kamera" -> checkCameraPermissionAndOpen()
                    "Hapus Foto Profil" -> deleteProfilePhoto()
                }
            }
            .show()
    }

    private fun deleteProfilePhoto() {
        val key = getPhotoStorageKey()
        val savedPath = photoPrefs.getString(key, null)

        photoPrefs.edit().remove(key).apply()

        if (!savedPath.isNullOrBlank()) {
            val file = File(savedPath)
            if (file.exists()) {
                file.delete()
            }
        }

        val safeName = key.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val defaultFile = File(File(filesDir, "profile_avatars"), "$safeName.jpg")
        if (defaultFile.exists()) {
            defaultFile.delete()
        }

        ivProfilePhoto?.apply {
            setImageDrawable(null)
            visibility = View.GONE
        }
        pendingCameraUri = null

        Toast.makeText(this, "Foto profil dihapus", Toast.LENGTH_SHORT).show()
    }

    private fun checkCameraPermissionAndOpen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val permission = Manifest.permission.CAMERA
            val granted = ContextCompat.checkSelfPermission(this, permission) ==
                    PackageManager.PERMISSION_GRANTED
            if (!granted) {
                cameraPermissionLauncher.launch(permission)
                return
            }
        }
        launchCameraInternal()
    }

    private fun launchCameraInternal() {
        val photosDir = File(cacheDir, "profile_images").apply { mkdirs() }
        val tempFile = File(photosDir, "temp_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            this,
            "${applicationContext.packageName}.fileprovider",
            tempFile
        )
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    private fun saveAndDisplayProfileUri(sourceUri: Uri) {
        try {
            val savedDir = File(filesDir, "profile_avatars").apply { mkdirs() }
            val safeName = getPhotoStorageKey().replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val destFile = File(savedDir, "$safeName.jpg")

            contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }

            photoPrefs.edit().putString(getPhotoStorageKey(), destFile.absolutePath).apply()
            ivProfilePhoto?.apply {
                visibility = View.VISIBLE
                setImageURI(null)
                setImageURI(Uri.fromFile(destFile))
            }
            Toast.makeText(this, "Foto profil diperbarui", Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            Toast.makeText(this, "Gagal menyimpan foto profil", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadSavedProfilePhoto() {
        val savedPath = photoPrefs.getString(getPhotoStorageKey(), null)
        if (!savedPath.isNullOrBlank()) {
            val file = File(savedPath)
            if (file.exists()) {
                ivProfilePhoto?.apply {
                    visibility = View.VISIBLE
                    setImageURI(Uri.fromFile(file))
                }
                return
            }
        }
        ivProfilePhoto?.apply {
            setImageDrawable(null)
            visibility = View.GONE
        }
    }

    private fun setupBottomNavigation() {
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigation)
        bottomNav.selectedItemId = R.id.nav_profile

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_profile -> true
                R.id.nav_home -> {
                    startActivity(Intent(this, DashboardActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_inventory -> {
                    startActivity(Intent(this, DashboardActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_add -> {
                    startActivity(Intent(this, AddFoodActivity::class.java))
                    true
                }
                R.id.nav_notification -> {
                    startActivity(Intent(this, NotificationActivity::class.java))
                    finish()
                    true
                }
                else -> false
            }
        }
    }

    private fun updateReminderStatus(isEnabled: Boolean) {
        tvReminderStatus.text = if (isEnabled) {
            "● Pengingat sedang aktif"
        } else {
            "● Pengingat sedang nonaktif"
        }

        tvReminderStatus.setTextColor(
            getColor(
                if (isEnabled) {
                    R.color.sage_green
                } else {
                    R.color.expiry_red
                }
            )
        )
    }

    private fun showLogoutDialog() {
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Keluar dari Akun")
            .setMessage("Apakah kamu yakin ingin keluar?")
            .setNegativeButton("Batal") { d, _ ->
                d.dismiss()
            }
            .setPositiveButton("Keluar") { _, _ ->
                sessionOwnerManager.clearSession()
                auth.signOut()

                val intent = Intent(
                    this,
                    LoginActivity::class.java
                )

                intent.flags =
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TASK

                startActivity(intent)
                finish()
            }
            .create()

        dialog.show()

        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
            ?.setTextColor(Color.parseColor("#C62828"))
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_NEGATIVE)
            ?.setTextColor(Color.parseColor("#3F7D44"))
    }
}