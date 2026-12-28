package com.hidespace.launcher

import android.os.Bundle
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.content.Context
import android.widget.*
import android.text.Editable
import android.text.TextWatcher
import androidx.appcompat.app.AppCompatActivity
import androidx.viewpager2.widget.ViewPager2
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.GridLayoutManager

class MainActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var homePager: ViewPager2
    private lateinit var drawerPager: ViewPager2
    private lateinit var drawer: LinearLayout
    private lateinit var homeDots: LinearLayout
    private lateinit var drawerDots: LinearLayout
    private lateinit var search: EditText

    private val apps = mutableListOf<AppInfo>()
    private val hidden = mutableSetOf<String>()
    private var drawerOpen = false

    data class AppInfo(
        val name: String,
        val packageName: String,
        val icon: android.graphics.drawable.Drawable
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE

        hidden.addAll(
            getSharedPreferences("hidespace", MODE_PRIVATE)
                .getStringSet("hidden", emptySet()) ?: emptySet()
        )

        loadApps()
        createInterface()
    }

    private fun loadApps() {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        @Suppress("DEPRECATION")
        val installed = packageManager.queryIntentActivities(intent, 0)

        apps.clear()

        installed.forEach {
            val info = it.activityInfo
            if (info.packageName != packageName) {
                apps.add(
                    AppInfo(
                        it.loadLabel(packageManager).toString(),
                        info.packageName,
                        it.loadIcon(packageManager)
                    )
                )
            }
        }

        apps.sortBy { it.name.lowercase() }
    }

    private fun createInterface() {
        root = object : FrameLayout(this) {
            private var startY = 0f
            private var startX = 0f

            override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startY = event.rawY
                        startX = event.rawX
                    }

                    MotionEvent.ACTION_UP -> {
                        val dy = event.rawY - startY
                        val dx = event.rawX - startX

                        if (!drawerOpen && dy < -110 &&
                            kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.3f
                        ) {
                            openDrawer()
                        } else if (drawerOpen && dy > 130 &&
                            kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.3f
                        ) {
                            closeDrawer()
                        }
                    }
                }
                return super.dispatchTouchEvent(event)
            }
        }

        root.setBackgroundColor(Color.rgb(15, 15, 22))
        setContentView(root)

        createHome()
        createDrawer()
    }

    private fun createHome() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        homePager = ViewPager2(this).apply {
            orientation = ViewPager2.ORIENTATION_HORIZONTAL
            adapter = object : RecyclerView.Adapter<HomeHolder>() {
                override fun getItemCount() = 2

                override fun onCreateViewHolder(parent: android.view.ViewGroup, type: Int): HomeHolder {
                    return HomeHolder(FrameLayout(this@MainActivity))
                }

                override fun onBindViewHolder(holder: HomeHolder, position: Int) {
                    holder.view.setBackgroundColor(Color.TRANSPARENT)
                }
            }
        }

        homeDots = makeDots(2)

        layout.addView(
            homePager,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        layout.addView(
            homeDots,
            LinearLayout.LayoutParams(-1, 45)
        )

        root.addView(layout)

        homePager.registerOnPageChangeCallback(
            object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    updateDots(homeDots, position)
                }
            }
        )
    }

    private class HomeHolder(val view: View) :
        RecyclerView.ViewHolder(view)

    private fun createDrawer() {
        drawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(15, 15, 22))
            visibility = View.GONE
        }

        search = EditText(this).apply {
            hint = "Search applications"
            setHintTextColor(Color.LTGRAY)
            setTextColor(Color.WHITE)
            textSize = 16f
            setSingleLine(true)
            setPadding(24, 12, 24, 12)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(40, 40, 52))
                cornerRadius = 30f
            }
        }

        val searchContainer = LinearLayout(this).apply {
            setPadding(20, 30, 20, 15)
            addView(search, LinearLayout.LayoutParams(-1, 55))
        }

        drawerPager = ViewPager2(this).apply {
            orientation = ViewPager2.ORIENTATION_HORIZONTAL
            adapter = DrawerAdapter()
            offscreenPageLimit = 2
        }

        drawerDots = makeDots(6)

        drawer.addView(searchContainer)
        drawer.addView(
            drawerPager,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )
        drawer.addView(drawerDots, LinearLayout.LayoutParams(-1, 45))

        root.addView(drawer)

        drawerPager.registerOnPageChangeCallback(
            object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    updateDots(drawerDots, position)
                }
            }
        )

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                refreshDrawer()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private inner class DrawerAdapter :
        RecyclerView.Adapter<DrawerHolder>() {

        override fun getItemCount() = 6

        override fun onCreateViewHolder(parent: android.view.ViewGroup, type: Int): DrawerHolder {
            val grid = RecyclerView(this@MainActivity)
            grid.layoutManager = GridLayoutManager(this@MainActivity, 4)
            return DrawerHolder(grid)
        }

        override fun onBindViewHolder(holder: DrawerHolder, position: Int) {
            val visibleApps = filteredApps()
            val start = position * 20
            val pageApps = visibleApps.drop(start).take(20)

            holder.grid.adapter = AppAdapter(pageApps)
        }
    }

    private class DrawerHolder(val grid: RecyclerView) :
        RecyclerView.ViewHolder(grid)

    private inner class AppAdapter(
        private val items: List<AppInfo>
    ) : RecyclerView.Adapter<AppHolder>() {

        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: android.view.ViewGroup, type: Int): AppHolder {
            val box = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(4, 12, 4, 12)
            }

            val icon = ImageView(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams(52, 52)
            }

            val label = TextView(this@MainActivity).apply {
                gravity = Gravity.CENTER
                textSize = 11f
                setTextColor(Color.WHITE)
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            }

            box.addView(icon)
            box.addView(label)

            return AppHolder(box, icon, label)
        }

        override fun onBindViewHolder(holder: AppHolder, position: Int) {
            val app = items[position]

            holder.icon.setImageDrawable(app.icon)
            holder.label.text = app.name

            holder.itemView.setOnClickListener {
                val launch = packageManager.getLaunchIntentForPackage(app.packageName)
                if (launch != null) startActivity(launch)
            }

            holder.itemView.setOnLongClickListener {
                toggleHidden(app)
                true
            }
        }
    }

    private class AppHolder(
        view: View,
        val icon: ImageView,
        val label: TextView
    ) : RecyclerView.ViewHolder(view)

    private fun filteredApps(): List<AppInfo> {
        val query = search.text.toString().trim()

        return apps.filter {
            it.packageName !in hidden &&
            it.name.contains(query, ignoreCase = true)
        }
    }

    private fun refreshDrawer() {
        drawerPager.adapter = DrawerAdapter()
        drawerPager.setCurrentItem(0, false)
    }

    private fun toggleHidden(app: AppInfo) {
        if (!hidden.add(app.packageName)) {
            hidden.remove(app.packageName)
        }

        getSharedPreferences("hidespace", MODE_PRIVATE)
            .edit()
            .putStringSet("hidden", hidden.toSet())
            .apply()

        refreshDrawer()

        Toast.makeText(
            this,
            if (app.packageName in hidden)
                "${app.name} hidden"
            else "${app.name} visible",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun makeDots(count: Int): LinearLayout {
        return LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL

            repeat(count) {
                val dot = View(this@MainActivity)
                val params = LinearLayout.LayoutParams(9, 9)
                params.setMargins(6, 0, 6, 0)
                dot.layoutParams = params
                dot.background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(Color.WHITE)
                }
                addView(dot)
            }

            updateDots(this, 0)
        }
    }

    private fun updateDots(container: LinearLayout, selected: Int) {
        for (i in 0 until container.childCount) {
            container.getChildAt(i).alpha =
                if (i == selected) 1f else 0.35f
        }
    }

    private fun openDrawer() {
        if (drawerOpen) return
        drawerOpen = true
        drawer.visibility = View.VISIBLE
        drawerPager.setCurrentItem(0, false)
    }

    private fun closeDrawer() {
        drawerOpen = false
        drawer.visibility = View.GONE
        search.setText("")
        search.clearFocus()
    }

    override fun onBackPressed() {
        if (drawerOpen) {
            closeDrawer()
        } else {
            super.onBackPressed()
        }
    }
}
