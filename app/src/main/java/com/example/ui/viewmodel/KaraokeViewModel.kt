package com.example.ui.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.KaraokeDatabase
import com.example.data.KaraokeRepository
import com.example.data.Playlist
import com.example.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class KaraokeViewModel(application: Application) : AndroidViewModel(application) {

    private val db = KaraokeDatabase.getDatabase(application)
    private val repository = KaraokeRepository(db.songDao(), db.playlistDao())

    val allSongs: StateFlow<List<Song>> = repository.allSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlineSongs: StateFlow<List<Song>> = repository.offlineSongs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<Playlist>> = repository.allPlaylists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchQuery = MutableStateFlow("")
    
    private val _searchResults = MutableStateFlow<List<Song>>(emptyList())
    val searchResults: StateFlow<List<Song>> = _searchResults.asStateFlow()

    private val _downloadingSongs = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadingSongs: StateFlow<Map<String, Float>> = _downloadingSongs.asStateFlow()

    private val _activeSong = MutableStateFlow<Song?>(null)
    val activeSong: StateFlow<Song?> = _activeSong.asStateFlow()

    private val _currentQueue = MutableStateFlow<List<Song>>(emptyList())
    val currentQueue: StateFlow<List<Song>> = _currentQueue.asStateFlow()

    private val _activePlaylist = MutableStateFlow<Playlist?>(null)
    val activePlaylist: StateFlow<Playlist?> = _activePlaylist.asStateFlow()

    private val _songsInActivePlaylist = MutableStateFlow<List<Song>>(emptyList())
    val songsInActivePlaylist: StateFlow<List<Song>> = _songsInActivePlaylist.asStateFlow()

    // Vocal Feedback Audio Pass-through controls
    private val _micEnabled = MutableStateFlow(false)
    val micEnabled: StateFlow<Boolean> = _micEnabled.asStateFlow()

    private val _micErrorMessage = MutableStateFlow<String?>(null)
    val micErrorMessage: StateFlow<String?> = _micErrorMessage.asStateFlow()

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var micJob: kotlinx.coroutines.Job? = null

    init {
        // Run initial empty search to load defaults
        onSearchQueryChanged("")
    }

    fun onSearchQueryChanged(query: String) {
        searchQuery.value = query
        viewModelScope.launch {
            _searchResults.value = repository.searchSongs(query)
        }
    }

    fun selectSong(song: Song) {
        _activeSong.value = song
    }

    fun addToQueue(song: Song) {
        _currentQueue.value = _currentQueue.value + song
        if (_activeSong.value == null) {
            playNextQueue()
        }
    }

    fun removeFromQueue(songId: Int) {
        _currentQueue.value = _currentQueue.value.filter { it.id != songId }
    }

    fun playNextQueue() {
        val queue = _currentQueue.value
        if (queue.isNotEmpty()) {
            val nextSong = queue.first()
            _activeSong.value = nextSong
            _currentQueue.value = queue.drop(1)
        } else {
            _activeSong.value = null
        }
    }

    fun createPlaylist(name: String, description: String?) {
        viewModelScope.launch {
            repository.createPlaylist(name, description)
        }
    }

    fun deletePlaylist(id: Int) {
        viewModelScope.launch {
            repository.deletePlaylist(id)
            if (_activePlaylist.value?.id == id) {
                _activePlaylist.value = null
                _songsInActivePlaylist.value = emptyList()
            }
        }
    }

    fun loadPlaylistSongs(playlist: Playlist) {
        _activePlaylist.value = playlist
        viewModelScope.launch {
            repository.getSongsInPlaylist(playlist.id).collect {
                _songsInActivePlaylist.value = it
            }
        }
    }

    fun addSongToPlaylist(playlistId: Int, song: Song) {
        viewModelScope.launch {
            repository.addSongToPlaylist(playlistId, song)
        }
    }

    fun removeSongFromPlaylist(playlistId: Int, songId: Int) {
        viewModelScope.launch {
            repository.removeSongFromPlaylist(playlistId, songId)
            // Reload if current
            _activePlaylist.value?.let { loadPlaylistSongs(it) }
        }
    }

    fun downloadSongOffline(song: Song) {
        val videoId = song.youtubeVideoId ?: return
        if (_downloadingSongs.value.containsKey(videoId)) return

        viewModelScope.launch {
            _downloadingSongs.value = _downloadingSongs.value + (videoId to 0f)
            try {
                val downloaded = repository.downloadSong(getApplication(), song) { progress ->
                    _downloadingSongs.value = _downloadingSongs.value + (videoId to progress)
                }
                
                // If the downloading song is currently playing, update active status to play locally
                if (_activeSong.value?.youtubeVideoId == videoId) {
                    _activeSong.value = downloaded
                }
                
                // Remove from active downloads
                _downloadingSongs.value = _downloadingSongs.value - videoId
            } catch (e: Exception) {
                Log.e("KaraokeViewModel", "Error downloading song", e)
                _downloadingSongs.value = _downloadingSongs.value - videoId
            }
        }
    }

    // Toggle real device Audio Feedback Loop (Microphone in -> Earpieces/Speaker out)
    @SuppressLint("MissingPermission")
    fun toggleMicrophone(context: Context) {
        val state = !_micEnabled.value
        _micEnabled.value = state
        _micErrorMessage.value = null

        if (state) {
            startMicLoop(context)
        } else {
            stopMicLoop()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startMicLoop(context: Context) {
        stopMicLoop() // Safety cleanup

        micJob = viewModelScope.launch(Dispatchers.IO) {
            val sampleRate = 44100
            val channelInConfig = AudioFormat.CHANNEL_IN_MONO
            val channelOutConfig = AudioFormat.CHANNEL_OUT_MONO
            val audioFormat = AudioFormat.ENCODING_PCM_16BIT
            val minRecordBufferSize = AudioRecord.getMinBufferSize(sampleRate, channelInConfig, audioFormat)
            val minTrackBufferSize = AudioTrack.getMinBufferSize(sampleRate, channelOutConfig, audioFormat)

            val bufferSize = maxOf(minRecordBufferSize, minTrackBufferSize) * 2

            try {
                audioRecord = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    channelInConfig,
                    audioFormat,
                    bufferSize
                )

                audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(audioFormat)
                            .setSampleRate(sampleRate)
                            .setChannelMask(channelOutConfig)
                            .build()
                    )
                    .setBufferSizeInBytes(bufferSize)
                    .build()

                if (audioRecord?.state != AudioRecord.STATE_INITIALIZED || 
                    audioTrack?.state != AudioTrack.STATE_INITIALIZED) {
                    throw Exception("Failed to initialize audio devices. Please verify microphone hardware availability.")
                }

                audioRecord?.startRecording()
                audioTrack?.play()

                val audioBuffer = ByteArray(1024)
                while (_micEnabled.value) {
                    val readBytes = audioRecord?.read(audioBuffer, 0, audioBuffer.size) ?: 0
                    if (readBytes > 0) {
                        audioTrack?.write(audioBuffer, 0, readBytes)
                    }
                }
            } catch (e: SecurityException) {
                withContext(Dispatchers.Main) {
                    _micEnabled.value = false
                    _micErrorMessage.value = "Microphone permission is required for real-time vocal feedback!"
                }
            } catch (e: Exception) {
                Log.e("KaraokeViewModel", "MIC Loop Exception", e)
                withContext(Dispatchers.Main) {
                    _micEnabled.value = false
                    _micErrorMessage.value = "Audio monitoring starting error: ${e.localizedMessage}"
                }
            } finally {
                cleanupAudioResources()
            }
        }
    }

    private fun stopMicLoop() {
        _micEnabled.value = false
        micJob?.cancel()
        micJob = null
        cleanupAudioResources()
    }

    private fun cleanupAudioResources() {
        try {
            audioRecord?.apply {
                if (recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    stop()
                }
                release()
            }
        } catch (e: Exception) {
            Log.e("KaraokeViewModel", "Error stopping audioRecord", e)
        } finally {
            audioRecord = null
        }

        try {
            audioTrack?.apply {
                if (playState == AudioTrack.PLAYSTATE_PLAYING) {
                    stop()
                }
                release()
            }
        } catch (e: Exception) {
            Log.e("KaraokeViewModel", "Error stopping audioTrack", e)
        } finally {
            audioTrack = null
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopMicLoop()
    }
}
