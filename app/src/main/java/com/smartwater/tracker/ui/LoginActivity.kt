package com.smartwater.tracker.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.smartwater.tracker.databinding.ActivityLoginBinding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val auth = FirebaseAuth.getInstance()
    private val firebaseConfigError by lazy { resolveFirebaseConfigError() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        firebaseConfigError?.let { message ->
            showConfigurationError(message)
            return
        }

        // Check if already logged in
        if (auth.currentUser != null) {
            navigateToMain()
            return
        }

        setupClickListeners()
    }

    private fun setupClickListeners() {
        binding.btnLogin.setOnClickListener {
            if (!ensureFirebaseConfigured()) return@setOnClickListener

            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            showLoading(true)
            auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener {
                    showLoading(false)
                    navigateToMain()
                }
                .addOnFailureListener { e ->
                    showLoading(false)
                    Toast.makeText(this, "Login failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }

        binding.btnRegister.setOnClickListener {
            if (!ensureFirebaseConfigured()) return@setOnClickListener

            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please fill all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (password.length < 6) {
                Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            showLoading(true)
            auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener {
                    showLoading(false)
                    navigateToMain()
                }
                .addOnFailureListener { e ->
                    showLoading(false)
                    Toast.makeText(this, "Registration failed: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }

        binding.tvForgotPassword.setOnClickListener {
            if (!ensureFirebaseConfigured()) return@setOnClickListener

            val email = binding.etEmail.text.toString().trim()
            if (email.isEmpty()) {
                Toast.makeText(this, "Enter your email first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            auth.sendPasswordResetEmail(email)
                .addOnSuccessListener {
                    Toast.makeText(this, "Reset email sent!", Toast.LENGTH_SHORT).show()
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Error: ${it.message}", Toast.LENGTH_SHORT).show()
                }
        }
    }

    private fun showLoading(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
        binding.btnLogin.isEnabled = !show
        binding.btnRegister.isEnabled = !show
    }

    private fun ensureFirebaseConfigured(): Boolean {
        val message = firebaseConfigError ?: return true
        showConfigurationError(message)
        return false
    }

    private fun showConfigurationError(message: String) {
        binding.btnLogin.isEnabled = false
        binding.btnRegister.isEnabled = false
        binding.tvForgotPassword.isEnabled = false
        binding.etEmail.isEnabled = false
        binding.etPassword.isEnabled = false
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun resolveFirebaseConfigError(): String? {
        val options = FirebaseApp.getInstance().options
        val apiKey = options.apiKey.orEmpty()
        val projectId = options.projectId.orEmpty()
        val appId = options.applicationId.orEmpty()

        val hasPlaceholderValue = listOf(apiKey, projectId, appId).any {
            it.isBlank() || it.contains("YOUR_", ignoreCase = true)
        }

        return if (hasPlaceholderValue) {
            "Firebase is not configured. Replace app/google-services.json with your real Firebase config and enable Email/Password auth."
        } else {
            null
        }
    }

    private fun navigateToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
