package com.nani.transkey

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {

    private lateinit var bottomNav: BottomNavigationView
    private lateinit var toolbar: MaterialToolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        toolbar = findViewById(R.id.topAppBar)
        bottomNav = findViewById(R.id.bottomNav)

        // Default screen: Keyboard
        if (savedInstanceState == null) {
            openKeyboard()
            bottomNav.selectedItemId = R.id.nav_keyboard
        }

        // Bottom navigation switching
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_keyboard -> {
                    openKeyboard()
                    true
                }
                R.id.nav_assistant -> {
                    openAssistant()
                    true
                }
                else -> false
            }
        }
    }

    private fun openKeyboard() {
        toolbar.title = "TransKey — ML Keyboard"
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, KeyboardFragment())
            .commit()
    }

    private fun openAssistant() {
        toolbar.title = "TransKey Assistant"
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, ChatFragment())
            .commit()
    }
}
