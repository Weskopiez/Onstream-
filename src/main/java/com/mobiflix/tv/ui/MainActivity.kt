package com.mobiflix.tv.ui

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.FragmentManager
import androidx.navigation.NavController
import androidx.navigation.fragment.findNavController
import androidx.navigation.nav_graph
import androidx.navigation.ui.setupActionBarWithNavController
import com.mobiflix.tv.R

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tv)

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as com.mobiflix.tv.ui.base.navigation.CustomNavHostFragment
        val navController = navHostFragment.navController

        setupActionBarWithNavController(navController, null)

        // Set up navigation button listener
        navController.addOnDestinationChangedListener { _, destination, _ ->
            // Handle back button behavior
            if (destination.id == R.id.fragment_tv_login || destination.id == R.id.fragment_tv_register) {
                supportActionBar?.setDisplayHomeAsUpEnabled(true)
            } else {
                supportActionBar?.setDisplayHomeAsUpEnabled(false)
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        val navController = findNavController(R.id.nav_host_fragment)
        return navController.navigateUp() || super.onSupportNavigateUp()
    }
}