package com.mobven.videocompress.mb_video_compress

import android.media.MediaCodec
import android.util.Log
import com.otaliastudios.transcoder.common.TrackType
import com.otaliastudios.transcoder.sink.DataSink
import java.nio.ByteBuffer

/**
 * Never hands MediaMuxer a sample whose timestamp goes backwards on its track.
 *
 * Some AAC encoders (seen: Xiaomi, Android 10, Qualcomm OMX) emit the end-of-stream
 * output buffer with presentationTimeUs = 0 and a non-empty payload. MPEG4Writer
 * rejects it ("do not support out of order frames"), aborts the track, and
 * MediaMuxer.stop() then throws "Failed to stop the muxer", failing the whole
 * transcode. Dropping that one sample costs ~20 ms of audio at most.
 */
internal class MonotonicTimestampDataSink(
    private val delegate: DataSink,
) : DataSink by delegate {

    private val lastTimestampUs = mutableMapOf<TrackType, Long>()

    override fun writeTrack(
        type: TrackType,
        byteBuffer: ByteBuffer,
        bufferInfo: MediaCodec.BufferInfo,
    ) {
        val last = lastTimestampUs[type]
        if (last != null && bufferInfo.presentationTimeUs < last) {
            Log.w(
                TAG,
                "dropping out-of-order $type sample: " +
                    "${bufferInfo.presentationTimeUs} < $last",
            )
            return
        }
        lastTimestampUs[type] = bufferInfo.presentationTimeUs
        delegate.writeTrack(type, byteBuffer, bufferInfo)
    }

    private companion object {
        const val TAG = "MonotonicTimestampSink"
    }
}
