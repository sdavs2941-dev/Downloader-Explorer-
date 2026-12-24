package com.exemplo.downloaderexplorer

import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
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

class ShareDownloadActivity : AppCompatActivity() {

    private var isAudioSelected = false
    private var sharedUrl: String? = null
    private var isDownloading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_share_download)

        val rootOverlay: FrameLayout = findViewById(R.id.rootOverlay)
        val rowMp3: LinearLayout = findViewById(R.id.rowMp3)
        val rowMp4: LinearLayout = findViewById(R.id.rowMp4)
        val radioMp3: View = findViewById(R.id.radioMp3)
        val radioMp4: View = findViewById(R.id.radioMp4)
        val btnPopupDownload: TextView = findViewById(R.id.btnPopupDownload)
        val tvPopupStatus: TextView = findViewById(R.id.tvPopupStatus)
        val popupProgress: ProgressBar = findViewById(R.id.popupProgress)

        // Fecha ao tocar fora do pop-up
        rootOverlay.setOnClickListener {
            if (!isDownloading) finish()
        }

        // Seleciona MP4 por padrão
        radioMp4.isSelected = true
        radioMp3.isSelected = false

        rowMp3.setOnClickListener {
            isAudioSelected = true
            radioMp3.isSelected = true
            radioMp4.isSelected = false
        }

        rowMp4.setOnClickListener {
            isAudioSelected = false
            radioMp4.isSelected = true
            radioMp3.isSelected = false
        }

        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            sharedUrl = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
        }

        if (sharedUrl.isNullOrEmpty()) {
            Toast.makeText(this, "Nenhum link recebido", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        btnPopupDownload.setOnClickListener {
            if (isDownloading) return@setOnClickListener
            val url = sharedUrl ?: return@setOnClickListener

            isDownloading = true
            btnPopupDownload.isEnabled = false
            btnPopupDownload.alpha = 0.6f
            tvPopupStatus.visibility = View.VISIBLE
            popupProgress.visibility = View.VISIBLE
            tvPopupStatus.text = "Iniciando motor..."

            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    YoutubeDL.getInstance().init(applicationContext)
                    FFmpeg.getInstance().init(applicationContext)

                    val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    val targetFolder = File(downloadDir, "DownloaderExplorer")
                    if (!targetFolder.exists()) targetFolder.mkdirs()

                    val request = YoutubeDLRequest(url)
                    request.addOption("-o", "${targetFolder.absolutePath}/%(title)s.%(ext)s")

                    if (isAudioSelected) {
                        request.addOption("-x")
                        request.addOption("--audio-format", "mp3")
                        request.addOption("--audio-quality", "192K")
                    } else {
                        request.addOption("-f", "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best")
                    }

                    YoutubeDL.getInstance().execute(request) { progress, _, _ ->
                        runOnUiThread {
                            if (progress >= 0) {
                                popupProgress.progress = progress.toInt()
                                tvPopupStatus.text = "Baixando... ${progress.toInt()}%"
                            }
                        }
                    }

                    withContext(Dispatchers.Main) {
                        Toast.makeText(
                            this@ShareDownloadActivity,
                            "Download concluído em Downloads/DownloaderExplorer",
                            Toast.LENGTH_LONG
                        ).show()
                        finish()
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        isDownloading = false
                        btnPopupDownload.isEnabled = true
                        btnPopupDownload.alpha = 1f
                        tvPopupStatus.text = "Erro: ${e.message}"
                    }
                }
            }
        }
    }
}
