package com.example.umanakama

import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.util.Log
import android.view.*
import android.widget.*
import androidx.core.content.ContextCompat

class OverlayService : Service() {
    companion object {
        private const val TEXT_SIZE_SP = 12f
    }

    private lateinit var overlayView: View
    private lateinit var windowManager: WindowManager
    private var captureHelper: ScreenCaptureHelper? = null
    private lateinit var floatingBallView: View
    private lateinit var exitZoneView: View
    private lateinit var menuView: View
    private var isInExitZone = false
    private var isMenuVisible = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {

        startForeground(1, createNotification())

        val resultCode = intent?.getIntExtra("resultCode", -1) ?: -1
        val data = intent?.getParcelableExtra<Intent>("data")
        if (data == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_view, null)
        overlayView.visibility = View.GONE

        val overlayParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        overlayParams.y = -200

        overlayView.setOnTouchListener(OverlayDragListener(overlayParams))

        windowManager.addView(overlayView, overlayParams)

        captureHelper = ScreenCaptureHelper(this, resultCode, data)
        captureHelper?.startCapturing { bitmap ->
            OcrProcessor.process(bitmap, this@OverlayService) { eventDetails ->
                if (eventDetails.startsWith("Event not found") || eventDetails.startsWith("Category not recognized") || eventDetails.startsWith("Not enough text")) {
                    overlayView.visibility = View.GONE
                    Log.d("UMA_DEBUG", "Event Not Found")
                } else {
                    Log.d("UMA_DEBUG", "Calling ShowParsedEvents")
                    showParsedEvent(eventDetails)
                    overlayView.visibility = View.VISIBLE
                }
            }
        }

        setupFloatingBall()
        setupExitZone()
        setupFloatMenu()

        return START_NOT_STICKY
    }

    private fun setupFloatingBall() {
        floatingBallView = LayoutInflater.from(this).inflate(R.layout.float_ball, null)

        val sizePx = (68 * resources.displayMetrics.density + 0.5f).toInt()
        val ballParams = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        ballParams.x = 0
        ballParams.y = 300

        floatingBallView.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0
            private var initialY = 0
            private var initialTouchX = 0f
            private var initialTouchY = 0f
            private var isDragging = false

            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = ballParams.x
                        initialY = ballParams.y
                        initialTouchX = event.rawX
                        initialTouchY = event.rawY
                        exitZoneView.visibility = View.VISIBLE
                        isDragging = false
                        return true
                    }

                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.rawX - initialTouchX
                        val dy = event.rawY - initialTouchY
                        if (dx * dx + dy * dy > 25) isDragging = true
                        ballParams.x = initialX + dx.toInt()
                        ballParams.y = initialY + dy.toInt()
                        windowManager.updateViewLayout(floatingBallView, ballParams)

                        val exitLoc = IntArray(2)
                        exitZoneView.getLocationOnScreen(exitLoc)
                        val exitX = exitLoc[0]
                        val exitY = exitLoc[1]

                        isInExitZone = ballParams.x in exitX..(exitX + exitZoneView.width) &&
                                ballParams.y in exitY..(exitY + exitZoneView.height)

                        exitZoneView.alpha = if (isInExitZone) 1f else 0.5f
                        return true
                    }

                    MotionEvent.ACTION_UP -> {
                        exitZoneView.visibility = View.GONE
                        if (isInExitZone) {
                            stopSelf()
                        } else if (!isDragging) {
                            isMenuVisible = !isMenuVisible
                            menuView.visibility = if (isMenuVisible) View.VISIBLE else View.GONE
                        } else {
                            val screenWidth = resources.displayMetrics.widthPixels
                            ballParams.x = if (ballParams.x < screenWidth / 2) -screenWidth / 2 else screenWidth / 2
                            windowManager.updateViewLayout(floatingBallView, ballParams)
                        }
                        return true
                    }
                }
                return false
            }
        })

        windowManager.addView(floatingBallView, ballParams)
    }

    private fun setupExitZone() {
        exitZoneView = LayoutInflater.from(this).inflate(R.layout.exit_zone, null)
        val exitParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        exitParams.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        exitParams.y = 100
        exitZoneView.visibility = View.GONE
        windowManager.addView(exitZoneView, exitParams)
    }

    private fun setupFloatMenu() {
        menuView = LayoutInflater.from(this).inflate(R.layout.float_menu, null)
        val menuParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        menuParams.x = 150
        menuParams.y = 400
        menuView.visibility = View.GONE

        menuView.findViewById<Button>(R.id.btn_exit).setOnClickListener { stopSelf() }
        menuView.findViewById<Button>(R.id.btn_temp1).setOnClickListener {
            Log.d("UMA_DEBUG", "Temporary Option 1 clicked")
        }
        menuView.findViewById<Button>(R.id.btn_temp2).setOnClickListener {
            Log.d("UMA_DEBUG", "Temporary Option 2 clicked")
        }

        windowManager.addView(menuView, menuParams)
    }

    private fun showParsedEvent(eventDetails: String) {
        val container = overlayView.findViewById<LinearLayout>(R.id.eventBlockContainer)
        val headerTextView = overlayView.findViewById<TextView>(R.id.headerText)

        container.removeAllViews()

        val lines = eventDetails.split("\n")
        val eventName = lines.firstOrNull()?.trim() ?: "Event"
        val contentLines = lines.drop(1).filter { it.isNotBlank() }
        headerTextView.text = eventName

        val labelBlockRegex = Regex("""^([A-Za-z]+):\s*(.*)""")
        var currentBlock = mutableListOf<String>()
        var currentLabel: String? = null

        Log.d("UMA_DEBUG", "Looking for event")

        for (line in contentLines) {
            val match = labelBlockRegex.find(line)
            if (match != null) {
                if (currentBlock.isNotEmpty()) {
                    addEventBlock(container, currentLabel ?: "", currentBlock)
                }
                currentLabel = match.groupValues[1]
                currentBlock = mutableListOf(match.groupValues[2])
            } else {
                currentBlock.add(line)
            }
        }

        if (currentBlock.isNotEmpty()) {
            addEventBlock(container, currentLabel ?: "", currentBlock)
        }
    }

    private fun addEventBlock(container: LinearLayout, label: String, lines: List<String>) {
        val blockLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ContextCompat.getDrawable(this@OverlayService, R.drawable.event_block_background)
            setPadding(24, 20, 24, 20)
        }

        // Measure label width for consistent spacing
        val labelView = TextView(this).apply {
            text = "$label:"
            setTextColor(Color.LTGRAY)
            textSize = TEXT_SIZE_SP
        }
        labelView.measure(0, 0)
        val labelWidth = labelView.measuredWidth
        val labelMargin = 32

        for ((index, line) in lines.withIndex()) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val labelOrSpacer = if (index == 0) {
                labelView
            } else {
                Space(this).apply {
                    layoutParams = LinearLayout.LayoutParams(labelWidth, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        rightMargin = labelMargin
                    }
                }
            }

            val contentView = TextView(this).apply {
                text = line
                setTextColor(Color.WHITE)
                textSize = TEXT_SIZE_SP
            }

            val labelParams = LinearLayout.LayoutParams(labelWidth, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                rightMargin = labelMargin
            }
            labelOrSpacer.layoutParams = labelParams

            rowLayout.addView(labelOrSpacer)
            rowLayout.addView(contentView)
            blockLayout.addView(rowLayout)
        }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = 16
        }

        container.addView(blockLayout, params)
    }



    override fun onDestroy() {
        super.onDestroy()
        if (::overlayView.isInitialized) windowManager.removeView(overlayView)
        if (::floatingBallView.isInitialized) windowManager.removeView(floatingBallView)
        if (::exitZoneView.isInitialized) windowManager.removeView(exitZoneView)
        if (::menuView.isInitialized) windowManager.removeView(menuView)
        captureHelper?.stopCapturing()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotification(): Notification {
        val channelId = "umanakama_overlay"
        val channelName = "UmaNakama Overlay Service"
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                channelName,
                NotificationManager.IMPORTANCE_LOW
            )
            notificationManager.createNotificationChannel(channel)

            return Notification.Builder(this, channelId)
                .setContentTitle("UmaNakama Running")
                .setContentText("Overlay service is active")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .build()
        } else {
            return Notification.Builder(this)
                .setContentTitle("UmaNakama Running")
                .setContentText("Overlay service is active")
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .build()
        }
    }


    inner class OverlayDragListener(private val params: WindowManager.LayoutParams) : View.OnTouchListener {
        private var initialX = 0
        private var initialY = 0
        private var initialTouchX = 0f
        private var initialTouchY = 0f

        override fun onTouch(v: View, event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    windowManager.updateViewLayout(overlayView, params)
                    return true
                }
            }
            return false
        }
    }
}
