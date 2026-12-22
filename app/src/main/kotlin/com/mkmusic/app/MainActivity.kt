package com.mkmusic.app

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

data class AudioTrack(val title: String, val uri: android.net.Uri)

class MainActivity : AppCompatActivity() {

    private lateinit var player: ExoPlayer
    private lateinit var statusText: TextView
    private lateinit var listView: ListView
    private val tracks = mutableListOf<AudioTrack>()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            loadLocalAudio()
        } else {
            statusText.text = "Audio permission denied"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        player = ExoPlayer.Builder(this).build()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)
        }

        statusText = TextView(this).apply {
            text = "MK Music - Offline Player"
            textSize = 18f
        }

        val playPauseBtn = Button(this).apply {
            text = "Play / Pause"
            setOnClickListener {
                if (player.isPlaying) player.pause() else player.play()
            }
        }

        listView = ListView(this).apply {
            setOnItemClickListener { _, _, position, _ ->
                val track = tracks[position]
                statusText.text = "Playing: ${track.title}"
                player.setMediaItem(MediaItem.fromUri(track.uri))
                player.prepare()
                player.play()
            }
        }

        root.addView(statusText)
        root.addView(playPauseBtn)
        root.addView(listView)
        setContentView(root)

        checkPermissionAndLoad()
    }

    private fun checkPermissionAndLoad() {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED) {
            loadLocalAudio()
        } else {
            permissionLauncher.launch(perm)
        }
    }

    private fun loadLocalAudio() {
        tracks.clear()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"

        contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            "${MediaStore.Audio.Media.TITLE} ASC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val title = cursor.getString(titleCol) ?: "Unknown"
                val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                tracks.add(AudioTrack(title, uri))
            }
        }

        statusText.text = "Found ${tracks.size} songs"
        listView.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            tracks.map { it.title }
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        player.release()
    }
}
