package com.exemplo.downloaderexplorer

import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.os.Environment
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : AppCompatActivity() {

    private lateinit var etUrl: EditText
    private lateinit var btnPaste: TextView
    private lateinit var btnUpdateEngine: TextView
    private lateinit var btnStartDownload: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvStatus: TextView
    private lateinit var tvPercent: TextView

    private lateinit var formatChips: List<TextView>
    private var selectedAudioOnly = false
    private var selectedMaxHeight: Int? = 1080
    private var selectedAudioBitrate = "192K"
    private var isInitialized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etUrl = findViewById(R.id.etUrl)
        btnPaste = findViewById(R.id.btnPaste)
        btnUpdateEngine = findViewById(R.id.btnUpdateEngine)
        btnStartDownload = findViewById(R.id.btnStartDownload)
        progressBar = findViewById(R.id.progressBar)
        tvStatus = findViewById(R.id.tvStatus)
        tvPercent = findViewById(R.id.tvPercent)

        val chipBest: TextView = findViewById(R.id.chipBest)
        val chip1080: TextView = findViewById(R.id.chip1080)
        val chip720: TextView = findViewById(R.id.chip720)
        val chip480: TextView = findViewById(R.id.chip480)
        val chipMp3High: TextView = findViewById(R.id.chipMp3High)
        val chipMp3Med: TextView = findViewById(R.id.chipMp3Med)
        val chipMp3Low: TextView = findViewById(R.id.chipMp3Low)

        formatChips = listOf(chipBest, chip1080, chip720, chip480, chipMp3High, chipMp3Med, chipMp3Low)

        fun selectChip(active: TextView, audioOnly: Boolean, maxHeight: Int?, bitrate: String = "192K") {
            formatChips.forEach { it.isSelected = false }
            active.isSelected = true
            selectedAudioOnly = audioOnly
            selectedMaxHeight = maxHeight
            selectedAudioBitrate = bitrate
        }

        selectChip(chip1080, audioOnly = false, maxHeight = 1080)

        chipBest.setOnClickListener { selectChip(chipBest, false, null) }
        chip1080.setOnClickListener { selectChip(chip1080, false, 1080) }
        chip720.setOnClickListener { selectChip(chip720, false, 720) }
        chip480.setOnClickListener { selectChip(chip480, false, 480) }
        chipMp3High.setOnClickListener { selectChip(chipMp3High, true, null, "320K") }
        chipMp3Med.setOnClickListener { selectChip(chipMp3Med, true, null, "192K") }
        chipMp3Low.setOnClickListener { selectChip(chipMp3Low, true, null, "128K") }

        btnPaste.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipText = clipboard.primaryClip?.getItemAt(0)?.text?.toString()?.trim()
            if (!clipText.isNullOrEmpty()) {
                etUrl.setText(clipText)
                Toast.makeText(this, "Link colado!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Área de transferência vazia", Toast.LENGTH_SHORT).show()
            }
        }

        btnUpdateEngine.setOnClickListener {
            updateYtDlp()
        }

        btnStartDownload.setOnClickListener {
            val url = etUrl.text.toString().trim()
            if (url.isNotEmpty()) {
                startDownload(url)
            } else {
                Toast.makeText(this, "Cole um link válido!", Toast.LENGTH_SHORT).show()
            }
        }

        setControlsEnabled(false)
        initEngine()
    }

    private fun initEngine() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                YoutubeDL.getInstance().init(applicationContext)
                FFmpeg.getInstance().init(applicationContext)
                isInitialized = true
                withContext(Dispatchers.Main) {
                    tvStatus.text = "Pronto para baixar!"
                    setControlsEnabled(true)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    tvStatus.text = "Erro ao iniciar: ${e.message}"
                }
            }
        }
    }

    private fun updateYtDlp() {
        if (!isInitialized) return
        setControlsEnabled(false)
        tvStatus.text = "Atualizando yt-dlp..."

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val status = YoutubeDL.getInstance().updateYoutubeDL(applicationContext)
                withContext(Dispatchers.Main) {
                    tvStatus.text = "Motor atualizado: $status"
                    Toast.makeText(this@MainActivity, "Motor atualizado: $status", Toast.LENGTH_SHORT).show()
                    setControlsEnabled(true)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    tvStatus.text = "Falha ao atualizar: ${e.message}"
                    setControlsEnabled(true)
                }
            }
        }
    }

    private fun startDownload(url: String) {
        if (!isInitialized) return

        setControlsEnabled(false)
        progressBar.progress = 0
        tvPercent.text = "0%"
        tvStatus.text = if (selectedAudioOnly) "Preparando áudio MP3 ($selectedAudioBitrate)..." else "Preparando vídeo MP4..."

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val targetFolder = File(downloadDir, "DownloaderExplorer")
                if (!targetFolder.exists()) targetFolder.mkdirs()

                val request = YoutubeDLRequest(url)
                request.addOption("-o", "${targetFolder.absolutePath}/%(title)s.%(ext)s")

                if (selectedAudioOnly) {
                    request.addOption("-x")
                    request.addOption("--audio-format", "mp3")
                    request.addOption("--audio-quality", selectedAudioBitrate)
                } else {
                    val formatSelector = if (selectedMaxHeight != null) {
                        "bestvideo[height<=$selectedMaxHeight][ext=mp4]+bestaudio[ext=m4a]/best[height<=$selectedMaxHeight][ext=mp4]/best[height<=$selectedMaxHeight]/best"
                    } else {
                        "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best"
                    }
                    request.addOption("-f", formatSelector)
                }

                YoutubeDL.getInstance().execute(request) { progress, etaInSeconds, line ->
                    runOnUiThread {
                        if (progress >= 0) {
                            val pct = progress.toInt()
                            progressBar.progress = pct
                            tvPercent.text = "$pct%"
                            tvStatus.text = "Baixando... (faltam ~${etaInSeconds}s)"
                        } else {
                            tvStatus.text = line
                        }
                    }
                }

                withContext(Dispatchers.Main) {
                    progressBar.progress = 100
                    tvPercent.text = "100%"
                    tvStatus.text = "Concluído! Salvo em Downloads/DownloaderExplorer"
                    setControlsEnabled(true)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    tvStatus.text = "Erro no download: ${e.message}"
                    setControlsEnabled(true)
                }
            }
        }
    }

    private fun setControlsEnabled(enabled: Boolean) {
        btnStartDownload.isEnabled = enabled
        btnStartDownload.alpha = if (enabled) 1f else 0.6f
        btnUpdateEngine.isEnabled = enabled
    }
}
