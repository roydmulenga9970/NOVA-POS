package com.example.pos

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.lifecycle.lifecycleScope
import com.example.pos.data.AppDatabase
import com.example.pos.network.ApiClient
import com.example.pos.network.FeatureFlags
import com.example.pos.network.TokenStore
import com.example.pos.network.dto.CashierLoginRequestDto
import com.example.pos.sync.PendingSalesSyncWorker
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.io.IOException

class CashierLoginActivity : ComponentActivity() {

    private var staffSpinner: Spinner? = null
    private var staffNameEdit: EditText? = null
    private lateinit var pinDisplay: TextView
    private var currentPin = ""
    private var selectedStaff = ""
    private var isSubmitting = false

    private val cashierPrefs by lazy { getSharedPreferences("CashierPrefs", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (FeatureFlags.SERVER_MODE) {
            ApiClient.init(this)
        }

        val rootLayout = ConstraintLayout(this).apply {
            id = View.generateViewId()
            layoutParams = ViewGroup.LayoutParams(-1, -1)
            setBackgroundColor(Color.WHITE)
        }

        val scrollView = ScrollView(this).apply {
            id = View.generateViewId()
            layoutParams = ViewGroup.LayoutParams(-1, -1)
            isFillViewport = true
        }

        val container = LinearLayout(this).apply {
            id = View.generateViewId()
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            val padding = resources.getDimensionPixelSize(com.intuit.sdp.R.dimen._24sdp)
            setPadding(padding, padding, padding, padding)
        }

        val title = TextView(this).apply {
            id = View.generateViewId()
            text = "Cashier Login"
            textSize = resources.getDimension(com.intuit.ssp.R.dimen._20ssp)
            setTextColor(Color.BLACK)
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, resources.getDimensionPixelSize(com.intuit.sdp.R.dimen._24sdp))
        }

        val allCashiers = cashierPrefs.all.keys.toList()

        // Legacy mode: require pre-existing local cashiers. ServerMode: free-form name.
        if (!FeatureFlags.SERVER_MODE && allCashiers.isEmpty()) {
            val errorText = TextView(this).apply {
                text = "No cashiers registered.\n\nPlease log in as Admin to add staff in Settings."
                textSize = resources.getDimension(com.intuit.ssp.R.dimen._12ssp)
                setTextColor(Color.RED)
                gravity = Gravity.CENTER
                val p = resources.getDimensionPixelSize(com.intuit.sdp.R.dimen._16sdp)
                setPadding(p, p, p, p)
            }
            val backBtn = Button(this).apply {
                text = "Back to Selection"
                textSize = resources.getDimension(com.intuit.ssp.R.dimen._11ssp)
                setOnClickListener { finish() }
            }
            container.addView(title)
            container.addView(errorText)
            container.addView(backBtn)
            scrollView.addView(container)
            rootLayout.addView(scrollView)
            setContentView(rootLayout)
            return
        }

        if (FeatureFlags.SERVER_MODE) {
            staffNameEdit = EditText(this).apply {
                id = View.generateViewId()
                hint = "Cashier name (as on server)"
                inputType = InputType.TYPE_CLASS_TEXT
                textSize = resources.getDimension(com.intuit.ssp.R.dimen._12ssp)
                val params = LinearLayout.LayoutParams(-1, -2)
                params.bottomMargin = resources.getDimensionPixelSize(com.intuit.sdp.R.dimen._24sdp)
                layoutParams = params
            }
            container.addView(title)
            container.addView(staffNameEdit)
        } else {
            staffSpinner = Spinner(this).apply {
                id = View.generateViewId()
                val params = LinearLayout.LayoutParams(-1, -2)
                params.bottomMargin = resources.getDimensionPixelSize(com.intuit.sdp.R.dimen._24sdp)
                layoutParams = params
            }
            val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, allCashiers)
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            staffSpinner!!.adapter = adapter
            staffSpinner!!.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    selectedStaff = allCashiers[position]
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
            container.addView(title)
            container.addView(staffSpinner)
        }

        pinDisplay = TextView(this).apply {
            id = View.generateViewId()
            text = "Enter PIN"
            textSize = resources.getDimension(com.intuit.ssp.R.dimen._24ssp)
            setTextColor(Color.GRAY)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, resources.getDimensionPixelSize(com.intuit.sdp.R.dimen._32sdp))
        }

        val gridLayout = GridLayout(this).apply {
            id = View.generateViewId()
            columnCount = 3
            alignmentMode = GridLayout.ALIGN_BOUNDS
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.CENTER }
        }

        val buttons = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "OK")
        for (label in buttons) {
            gridLayout.addView(createNumberButton(label))
        }

        container.addView(pinDisplay)
        container.addView(gridLayout)
        scrollView.addView(container)
        rootLayout.addView(scrollView)

        setContentView(rootLayout)
    }

    private fun createNumberButton(label: String): Button {
        val size = resources.getDimensionPixelSize(com.intuit.sdp.R.dimen._60sdp)
        val margin = resources.getDimensionPixelSize(com.intuit.sdp.R.dimen._8sdp)
        return Button(this).apply {
            text = label
            textSize = resources.getDimension(com.intuit.ssp.R.dimen._18ssp)
            setTextColor(Color.WHITE)
            setBackgroundColor(if (label == "OK") Color.parseColor("#4CAF50") else if (label == "C") Color.parseColor("#F44336") else Color.parseColor("#2196F3"))

            val params = GridLayout.LayoutParams()
            params.width = size
            params.height = size
            params.setMargins(margin, margin, margin, margin)
            layoutParams = params

            setOnClickListener {
                handleInput(label)
            }
        }
    }

    private fun handleInput(input: String) {
        if (isSubmitting) return
        when (input) {
            "C" -> {
                currentPin = ""
                updateDisplay()
            }
            "OK" -> {
                if (currentPin.length < 4) {
                    Toast.makeText(this, "PIN must be at least 4 digits", Toast.LENGTH_SHORT).show()
                } else if (FeatureFlags.SERVER_MODE) {
                    submitToServer(currentPin)
                } else {
                    val savedPin = cashierPrefs.getString(selectedStaff, "")
                    if (savedPin == currentPin) {
                        navigateToDashboard(selectedStaff)
                    } else {
                        Toast.makeText(this, "Incorrect PIN", Toast.LENGTH_SHORT).show()
                        currentPin = ""
                        updateDisplay()
                    }
                }
            }
            else -> {
                if (currentPin.length < 6) {
                    currentPin += input
                    updateDisplay()
                }
            }
        }
    }

    private fun submitToServer(pin: String) {
        val name = staffNameEdit?.text?.toString()?.trim().orEmpty()
        if (name.isEmpty()) {
            Toast.makeText(this, "Please enter your name", Toast.LENGTH_SHORT).show()
            return
        }
        isSubmitting = true
        pinDisplay.text = "Verifying..."
        lifecycleScope.launch {
            try {
                val response = ApiClient.service().cashierLogin(
                    CashierLoginRequestDto(
                        businessId = FeatureFlags.DEFAULT_BUSINESS_ID,
                        name = name,
                        pin = pin
                    )
                )
                TokenStore.save(
                    this@CashierLoginActivity,
                    TokenStore.Identity(
                        token = response.accessToken,
                        employeeId = response.employeeId,
                        name = response.name,
                        role = response.role,
                        expiresAtIso = response.expiresAt
                    )
                )
                try {
                    AppDatabase.getDatabase(this@CashierLoginActivity).pendingSaleDao()
                        .requeueFailedAuthForIdentity(
                            FeatureFlags.DEFAULT_BUSINESS_ID,
                            response.employeeId
                        )
                } catch (e: Exception) {
                    android.util.Log.e(
                        "CashierLogin",
                        "Failed to requeue this employee's auth-failed sales",
                        e
                    )
                }
                PendingSalesSyncWorker.enqueueImmediate(
                    this@CashierLoginActivity.applicationContext
                )
                navigateToDashboard(response.name)
            } catch (e: HttpException) {
                val msg = if (e.code() == 401) "Invalid name or PIN" else "Login failed (${e.code()})"
                Toast.makeText(this@CashierLoginActivity, msg, Toast.LENGTH_SHORT).show()
                currentPin = ""
                updateDisplay()
                isSubmitting = false
            } catch (e: IOException) {
                Toast.makeText(this@CashierLoginActivity, "Cannot reach server. Check connection.", Toast.LENGTH_LONG).show()
                currentPin = ""
                updateDisplay()
                isSubmitting = false
            } catch (e: Exception) {
                Toast.makeText(this@CashierLoginActivity, "Login error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                currentPin = ""
                updateDisplay()
                isSubmitting = false
            }
        }
    }

    private fun updateDisplay() {
        if (currentPin.isEmpty()) {
            pinDisplay.text = "Enter PIN"
            pinDisplay.setTextColor(Color.GRAY)
        } else {
            pinDisplay.text = "•".repeat(currentPin.length)
            pinDisplay.setTextColor(Color.BLACK)
        }
    }

    private fun navigateToDashboard(name: String) {
        val intent = Intent(this, AdminDashboardActivity::class.java).apply {
            putExtra("IS_CASHIER", true)
            putExtra("STAFF_NAME", name)
        }
        startActivity(intent)
        finish()
    }
}
