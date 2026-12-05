package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Process
import android.util.Log
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Second-order Butterworth biquad filter (Direct Form II Transposed).
 */
internal class BiquadFilter(
  private val b0: Float,
  private val b1: Float,
  private val b2: Float,
  private val a1: Float,
  private val a2: Float,
) {
  private var z1: Float = 0f
  private var z2: Float = 0f

  fun processSample(x: Float): Float {
    val y = b0 * x + z1
    z1 = b1 * x - a1 * y + z2
    z2 = b2 * x - a2 * y
    return y
  }

  companion object {
    private const val BUTTERWORTH_Q = 0.70710678

    fun highPass(sampleRateHz: Double, cutoffHz: Double): BiquadFilter {
      val w0 = 2.0 * PI * cutoffHz / sampleRateHz
      val cosW0 = cos(w0)
      val alpha = sin(w0) / (2.0 * BUTTERWORTH_Q)
      val a0 = 1.0 + alpha
      return BiquadFilter(
        b0 = ((1.0 + cosW0) / 2.0 / a0).toFloat(),
        b1 = (-(1.0 + cosW0) / a0).toFloat(),
        b2 = ((1.0 + cosW0) / 2.0 / a0).toFloat(),
        a1 = ((-2.0 * cosW0) / a0).toFloat(),
        a2 = ((1.0 - alpha) / a0).toFloat(),
      )
    }

    fun lowPass(sampleRateHz: Double, cutoffHz: Double): BiquadFilter {
      val w0 = 2.0 * PI * cutoffHz / sampleRateHz
      val cosW0 = cos(w0)
      val alpha = sin(w0) / (2.0 * BUTTERWORTH_Q)
      val a0 = 1.0 + alpha
      return BiquadFilter(
        b0 = ((1.0 - cosW0) / 2.0 / a0).toFloat(),
        b1 = ((1.0 - cosW0) / a0).toFloat(),
        b2 = ((1.0 - cosW0) / 2.0 / a0).toFloat(),
        a1 = ((-2.0 * cosW0) / a0).toFloat(),
        a2 = ((1.0 - alpha) / a0).toFloat(),
      )
    }
  }
}

/**
 * Telephony voice band-pass filter (300 Hz – 3400 Hz) implemented as cascaded 2nd-order
 * Butterworth high-pass and low-pass filters. Strips low-frequency handling rumble and
 * high-frequency hiss before high-gain remote voice amplification.
 */
internal class VoiceBandPassFilter(
  sampleRateHz: Double = EnhancedAudioRecordBackend.SAMPLE_RATE_HZ.toDouble(),
  lowCutHz: Double = VOICE_LOW_CUT_HZ,
  highCutHz: Double = VOICE_HIGH_CUT_HZ,
) {
  private val highPass = BiquadFilter.highPass(sampleRateHz, lowCutHz)
  private val lowPass = BiquadFilter.lowPass(sampleRateHz, highCutHz)

  fun processSample(x: Float): Float = lowPass.processSample(highPass.processSample(x))

  companion object {
    const val VOICE_LOW_CUT_HZ = 300.0
    const val VOICE_HIGH_CUT_HZ = 3400.0
  }
}

/**
 * Real-time PCM 16-bit Voice Band-Pass Filter (300–3400 Hz) + Dual-Threshold Automatic Gain
 * Control (AGC) + 85% hyperbolic `tanh` Soft-Clipping Limiter:
 * - Remote/quiet voice (RMS 50..2500): dynamic 8.0x to 12.0x (+18 dB to +21 dB) boost with
 *   fast attack (~10 ms) and smooth release (~150 ms) to prevent pumping.
 * - Near-end user voice (RMS > 3000): drops gain to 1.2x–1.5x and applies hyperbolic `tanh`
 *   soft-clipping around 85% of [Short.MAX_VALUE] so loud speech never clips or distorts.
 */
internal class VoiceGainCompressor(
  sampleRateHz: Int = EnhancedAudioRecordBackend.SAMPLE_RATE_HZ,
  private val remoteMinRms: Float = REMOTE_VOICE_MIN_RMS,
  private val remoteMaxRms: Float = REMOTE_VOICE_MAX_RMS,
  private val nearVoiceThresholdRms: Float = NEAR_VOICE_THRESHOLD_RMS,
  private val maxRemoteGain: Float = MAX_REMOTE_GAIN,
  private val minRemoteGain: Float = MIN_REMOTE_GAIN,
  private val maxNearGain: Float = MAX_NEAR_GAIN,
  private val minNearGain: Float = MIN_NEAR_GAIN,
  private val softKneeRatio: Float = SOFT_KNEE_RATIO,
  private val enableBandPassFilter: Boolean = true,
) {
  private val bandPassFilter = VoiceBandPassFilter(sampleRateHz = sampleRateHz.toDouble())
  private val subBlockSamples = (sampleRateHz * SUB_BLOCK_MS / 1000).coerceAtLeast(64)
  private val attackCoeff: Float
  private val releaseCoeff: Float
  private var smoothedGain: Float = 1.0f

  init {
    val subBlockSec = subBlockSamples.toDouble() / sampleRateHz.toDouble()
    attackCoeff = (1.0 - exp(-subBlockSec / ATTACK_TIME_SEC)).toFloat()
    releaseCoeff = (1.0 - exp(-subBlockSec / RELEASE_TIME_SEC)).toFloat()
  }

  fun processPcm16InPlace(samples: ShortArray, count: Int): Int {
    if (count <= 0) return 0

    // Measure pre-filter raw hardware peak for silent-source watchdog accuracy
    var rawPeak = 0
    for (i in 0 until count) {
      val absVal = abs(samples[i].toInt())
      if (absVal > rawPeak) rawPeak = absVal
    }

    val maxSample = Short.MAX_VALUE.toFloat()
    val ceiling = maxSample - 1f
    val kneeThreshold = maxSample * softKneeRatio
    val headroom = (ceiling - kneeThreshold).coerceAtLeast(1f)

    var offset = 0
    val filteredBuf = FloatArray(subBlockSamples)

    while (offset < count) {
      val blockLen = minOf(subBlockSamples, count - offset)

      // 1. Apply 300 Hz - 3400 Hz voice band-pass filter before amplification
      var sumSquares = 0.0
      for (i in 0 until blockLen) {
        val raw = samples[offset + i].toFloat()
        val filtered = if (enableBandPassFilter) bandPassFilter.processSample(raw) else raw
        filteredBuf[i] = filtered
        sumSquares += filtered.toDouble() * filtered.toDouble()
      }

      // 2. Compute dual-threshold desired gain from filtered sub-block RMS
      val rms = sqrt(sumSquares / blockLen).toFloat()
      val desiredGain = computeDesiredGain(rms)

      // Fast attack (~10 ms) when gain decreases on loud near-end voice;
      // smooth release (~150 ms) when lifting gain for quiet remote voice.
      val coeff = if (desiredGain < smoothedGain) attackCoeff else releaseCoeff
      smoothedGain += (desiredGain - smoothedGain) * coeff

      // 3. Apply smoothed gain + hyperbolic tanh soft-clipping around 85% of Short.MAX_VALUE
      for (i in 0 until blockLen) {
        var scaled = filteredBuf[i] * smoothedGain
        val absScaled = abs(scaled)
        if (absScaled > kneeThreshold) {
          val excess = (absScaled - kneeThreshold) / headroom
          val limited = kneeThreshold + headroom * tanh(excess.toDouble()).toFloat()
          scaled = if (scaled >= 0f) limited else -limited
        }
        val clamped = scaled.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
        samples[offset + i] = clamped.toShort()
      }

      offset += blockLen
    }

    return rawPeak
  }

  internal fun computeDesiredGain(rms: Float): Float =
    when {
      // Below noise floor (< 50): keep 1.0x so dead silence isn't boosted into hiss
      rms < remoteMinRms -> 1.0f
      // Remote voice range (50..2500): dynamic 8.0x to 12.0x (+18 dB to +21 dB)
      rms <= remoteMaxRms -> {
        val t = ((rms - remoteMinRms) / (remoteMaxRms - remoteMinRms)).coerceIn(0f, 1f)
        maxRemoteGain + (minRemoteGain - maxRemoteGain) * t
      }
      // Smooth transition bridge between remote voice (2500) and near-end user voice (3000)
      rms <= nearVoiceThresholdRms -> {
        val t =
          ((rms - remoteMaxRms) / (nearVoiceThresholdRms - remoteMaxRms)).coerceIn(0f, 1f)
        minRemoteGain + (maxNearGain - minRemoteGain) * t
      }
      // Near-end user voice (> 3000): control gain smoothly between 1.2x and 1.5x
      else -> {
        val t = ((rms - nearVoiceThresholdRms) / 9000f).coerceIn(0f, 1f)
        maxNearGain + (minNearGain - maxNearGain) * t
      }
    }

  companion object {
    const val REMOTE_VOICE_MIN_RMS = 50f
    const val REMOTE_VOICE_MAX_RMS = 2500f
    const val NEAR_VOICE_THRESHOLD_RMS = 3000f
    const val MAX_REMOTE_GAIN = 12.0f
    const val MIN_REMOTE_GAIN = 8.0f
    const val MAX_NEAR_GAIN = 1.5f
    const val MIN_NEAR_GAIN = 1.2f
    const val SOFT_KNEE_RATIO = 0.85f
    const val ATTACK_TIME_SEC = 0.010 // ~10 ms
    const val RELEASE_TIME_SEC = 0.150 // ~150 ms
    private const val SUB_BLOCK_MS = 5
  }
}

/**
 * High-clarity call recorder built on [AudioRecord] (PCM 16-bit, 44100 Hz, preferring
 * [android.media.MediaRecorder.AudioSource.UNPROCESSED] on Xiaomi/HyperOS) + real-time hardware
 * AAC/M4A encoding ([MediaCodec] + [MediaMuxer]).
 *
 * Intentionally does NOT instantiate [android.media.audiofx.AcousticEchoCanceler] or
 * [android.media.audiofx.NoiseSuppressor], because both treat the remote caller's voice bleeding
 * from the earpiece as unwanted echo/noise and attenuate it severely. Instead, it runs a clean
 * 300–3400 Hz voice band-pass filter and dual-threshold 8x–12x remote voice AGC + 85% tanh
 * soft-clipping limiter in software.
 */
internal class EnhancedAudioRecordBackend(private val recorderContext: Context) : RecorderBackend {

  private var audioRecord: AudioRecord? = null
  private var encoder: MediaCodec? = null
  private var muxer: MediaMuxer? = null
  private var workerThread: Thread? = null

  private val isRunning = AtomicBoolean(false)
  private val latestRawPeakAmplitude = AtomicInteger(0)

  @SuppressLint("MissingPermission")
  override fun start(audioSource: Int, outputFile: File) {
    val minBufBytes =
      AudioRecord.getMinBufferSize(
        SAMPLE_RATE_HZ,
        AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT,
      )
    if (minBufBytes <= 0) {
      throw IllegalStateException("AudioRecord.getMinBufferSize returned invalid size=$minBufBytes")
    }
    val bufferSizeBytes = (minBufBytes * 4).coerceAtLeast(READ_CHUNK_SAMPLES * BYTES_PER_SAMPLE * 4)

    val audioFormat =
      AudioFormat.Builder()
        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
        .setSampleRate(SAMPLE_RATE_HZ)
        .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
        .build()

    val record =
      try {
        val builder =
          AudioRecord.Builder()
            .setAudioSource(audioSource)
            .setAudioFormat(audioFormat)
            .setBufferSizeInBytes(bufferSizeBytes)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          builder.setContext(recorderContext)
        }
        builder.build()
      } catch (e: Exception) {
        Log.e(
          TAG,
          "AudioRecord.Builder().build() failed for source=${CallAudioManager.audioSourceName(audioSource)}",
          e,
        )
        throw e
      }

    if (record.state != AudioRecord.STATE_INITIALIZED) {
      runCatching { record.release() }
      throw IllegalStateException(
        "AudioRecord failed to initialize for source=${CallAudioManager.audioSourceName(audioSource)}"
      )
    }

    val codec =
      try {
        val mediaFormat =
          MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, SAMPLE_RATE_HZ, CHANNEL_COUNT)
            .apply {
              setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
              setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE_BPS)
              setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, READ_CHUNK_SAMPLES * BYTES_PER_SAMPLE * 2)
            }
        MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
          configure(mediaFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
          start()
        }
      } catch (e: Exception) {
        Log.e(TAG, "Failed initializing AAC MediaCodec encoder", e)
        runCatching { record.release() }
        throw e
      }

    val mediaMuxer =
      try {
        MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      } catch (e: Exception) {
        Log.e(TAG, "Failed creating MediaMuxer for ${outputFile.name}", e)
        runCatching { codec.stop() }
        runCatching { codec.release() }
        runCatching { record.release() }
        throw e
      }

    try {
      record.startRecording()
      if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
        throw IllegalStateException("AudioRecord did not enter RECORDSTATE_RECORDING")
      }
    } catch (e: Exception) {
      Log.e(
        TAG,
        "AudioRecord.startRecording() failed for source=${CallAudioManager.audioSourceName(audioSource)}",
        e,
      )
      runCatching { mediaMuxer.release() }
      runCatching { codec.stop() }
      runCatching { codec.release() }
      runCatching { record.release() }
      throw e
    }

    audioRecord = record
    encoder = codec
    muxer = mediaMuxer
    latestRawPeakAmplitude.set(0)
    isRunning.set(true)

    val thread =
      Thread(
        { runCaptureAndEncodeLoop(record, codec, mediaMuxer) },
        "HyperAudioRecordAacEncoder",
      )
    workerThread = thread
    thread.start()

    Log.i(
      TAG,
      "EnhancedAudioRecordBackend started (ctx=${recorderContext.javaClass.simpleName}, " +
        "source=${CallAudioManager.audioSourceName(audioSource)}, session=${record.audioSessionId}, " +
        "AEC=disabled/none, NS=disabled/none, DSP=BandPass300-3400Hz+DualAGC8x12x) -> ${outputFile.name}",
    )
  }

  private fun runCaptureAndEncodeLoop(
    record: AudioRecord,
    codec: MediaCodec,
    mediaMuxer: MediaMuxer,
  ) {
    Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
    val compressor = VoiceGainCompressor(sampleRateHz = SAMPLE_RATE_HZ)
    val pcmShorts = ShortArray(READ_CHUNK_SAMPLES)
    val pcmBytes = ByteArray(READ_CHUNK_SAMPLES * BYTES_PER_SAMPLE)
    val bufferInfo = MediaCodec.BufferInfo()
    var muxerTrackIndex = -1
    var muxerStarted = false
    var totalSamplesEncoded = 0L

    fun drainEncoder(endOfStream: Boolean) {
      while (true) {
        val outIndex = codec.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000L else 0L)
        when {
          outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
            if (!endOfStream) break
          }
          outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
            if (!muxerStarted) {
              muxerTrackIndex = mediaMuxer.addTrack(codec.outputFormat)
              mediaMuxer.start()
              muxerStarted = true
            }
          }
          outIndex >= 0 -> {
            val outBuffer = codec.getOutputBuffer(outIndex)
            if (outBuffer != null && bufferInfo.size > 0 && muxerStarted && muxerTrackIndex >= 0) {
              if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                outBuffer.position(bufferInfo.offset)
                outBuffer.limit(bufferInfo.offset + bufferInfo.size)
                mediaMuxer.writeSampleData(muxerTrackIndex, outBuffer, bufferInfo)
              }
            }
            val isEos = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
            codec.releaseOutputBuffer(outIndex, false)
            if (isEos) break
          }
        }
      }
    }

    try {
      while (isRunning.get()) {
        val readCount = record.read(pcmShorts, 0, pcmShorts.size)
        if (readCount <= 0) {
          if (readCount < 0) {
            Log.w(TAG, "AudioRecord.read returned error code=$readCount")
          }
          continue
        }

        // Apply 300-3400Hz band-pass + dual-threshold 8x-12x remote voice AGC + 85% tanh limiter
        val rawPeak = compressor.processPcm16InPlace(pcmShorts, readCount)
        val prevPeak = latestRawPeakAmplitude.get()
        if (rawPeak > prevPeak) {
          latestRawPeakAmplitude.set(rawPeak)
        }

        val byteCount = readCount * BYTES_PER_SAMPLE
        ByteBuffer.wrap(pcmBytes, 0, byteCount)
          .order(ByteOrder.LITTLE_ENDIAN)
          .asShortBuffer()
          .put(pcmShorts, 0, readCount)

        var offset = 0
        while (offset < byteCount && isRunning.get()) {
          val inputIndex = codec.dequeueInputBuffer(10_000L)
          if (inputIndex >= 0) {
            val inputBuffer = codec.getInputBuffer(inputIndex) ?: continue
            inputBuffer.clear()
            val toWrite = minOf(inputBuffer.remaining(), byteCount - offset)
            inputBuffer.put(pcmBytes, offset, toWrite)
            val ptsUs = (totalSamplesEncoded * 1_000_000L) / SAMPLE_RATE_HZ
            codec.queueInputBuffer(inputIndex, 0, toWrite, ptsUs, 0)
            totalSamplesEncoded += toWrite / BYTES_PER_SAMPLE
            offset += toWrite
          }
          drainEncoder(endOfStream = false)
        }
      }

      // Signal EOS to MediaCodec and flush remaining AAC frames cleanly
      val eosIndex = codec.dequeueInputBuffer(20_000L)
      if (eosIndex >= 0) {
        val ptsUs = (totalSamplesEncoded * 1_000_000L) / SAMPLE_RATE_HZ
        codec.queueInputBuffer(eosIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
      }
      drainEncoder(endOfStream = true)
    } catch (e: Exception) {
      Log.e(TAG, "Error inside AudioRecord/AAC encoding loop", e)
    } finally {
      if (muxerStarted) {
        runCatching { mediaMuxer.stop() }.onFailure { Log.w(TAG, "MediaMuxer.stop failed", it) }
      }
      runCatching { mediaMuxer.release() }.onFailure { Log.w(TAG, "MediaMuxer.release failed", it) }
      runCatching { codec.stop() }.onFailure { Log.w(TAG, "MediaCodec.stop failed", it) }
      runCatching { codec.release() }.onFailure { Log.w(TAG, "MediaCodec.release failed", it) }
    }
  }

  override fun maxAmplitude(): Int = latestRawPeakAmplitude.getAndSet(0)

  override fun stopAndRelease() {
    isRunning.set(false)
    val record = audioRecord
    audioRecord = null
    if (record != null) {
      runCatching { record.stop() }.onFailure { Log.w(TAG, "AudioRecord.stop failed", it) }
    }
    val thread = workerThread
    workerThread = null
    if (thread != null && thread !== Thread.currentThread()) {
      runCatching { thread.join(2500L) }
    }
    if (record != null) {
      runCatching { record.release() }.onFailure { Log.w(TAG, "AudioRecord.release failed", it) }
    }
    encoder = null
    muxer = null
  }

  companion object {
    private const val TAG = "EnhancedAudioRecorder"
    const val SAMPLE_RATE_HZ = 44100
    const val BIT_RATE_BPS = 128000
    const val CHANNEL_COUNT = 1
    private const val BYTES_PER_SAMPLE = 2
    private const val READ_CHUNK_SAMPLES = 2048
  }
}

/**
 * Tries [EnhancedAudioRecordBackend] (AudioRecord UNPROCESSED + 300–3400 Hz band-pass + dual-threshold
 * 8x–12x remote voice AGC -> AAC) first, and falls back to [AndroidMediaRecorderBackend] only if a
 * device lacks a compatible encoder.
 */
internal class HybridCallRecorderBackend(private val recorderContext: Context) : RecorderBackend {
  private var delegate: RecorderBackend? = null

  override fun start(audioSource: Int, outputFile: File) {
    val enhanced = EnhancedAudioRecordBackend(recorderContext)
    try {
      enhanced.start(audioSource, outputFile)
      delegate = enhanced
    } catch (e: Exception) {
      Log.w(
        "HybridCallRecorder",
        "EnhancedAudioRecordBackend failed for source=${CallAudioManager.audioSourceName(audioSource)}; falling back to MediaRecorder",
        e,
      )
      runCatching { enhanced.stopAndRelease() }
      runCatching { if (outputFile.exists()) outputFile.delete() }
      val fallback = AndroidMediaRecorderBackend(recorderContext)
      fallback.start(audioSource, outputFile)
      delegate = fallback
    }
  }

  override fun maxAmplitude(): Int = delegate?.maxAmplitude() ?: 0

  override fun stopAndRelease() {
    val current = delegate
    delegate = null
    current?.stopAndRelease()
  }
}
