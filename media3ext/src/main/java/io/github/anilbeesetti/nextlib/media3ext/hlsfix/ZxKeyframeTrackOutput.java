package io.github.anilbeesetti.nextlib.media3ext.hlsfix;

import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.util.Log;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.extractor.ExtractorOutput;
import androidx.media3.extractor.TrackOutput;
import androidx.media3.common.util.ParsableByteArray;
import androidx.media3.common.DataReader;
import java.io.IOException;

/**
 * Wraps the video {@link TrackOutput} of an MPEG-TS track and repairs streams that contain no
 * intra (IDR) keyframes, such as intra-refresh H.264/HEVC broadcasts.
 *
 * <p>ExoPlayer's {@code SampleQueue} silently drops every sample until one carrying
 * {@link C#BUFFER_FLAG_KEY_FRAME} arrives (also required after each {@code splice()}). A stream
 * without IDRs therefore never renders video. This wrapper detects that situation and force-marks
 * samples as keyframes so playback can start from the first available frame.
 *
 * <p>Policy per video track: samples are force-marked as keyframes <em>until the first IDR NAL
 * unit is seen</em>, then the track switches permanently to native passthrough.
 *
 * <ul>
 *   <li>Streams with real keyframes: HLS segments start at IDR frames, so the first sample is
 *       already a keyframe and the force-marking is a no-op; after the first IDR the wrapper is
 *       fully inert and behaviour is byte-for-byte identical to the unmodified pipeline
 *       (keyframe-aligned seeks, natural splice handling).</li>
 *   <li>Keyframe-less (intra-refresh) streams: no IDR ever arrives, so every sample is marked and
 *       ExoPlayer renders from the first available frame, exactly like ffmpeg/VLC-based players.
 *       There is no detection delay, and the audio and video sample queues start at the same
 *       timestamp, so no buffering oscillation can build up.</li>
 * </ul>
 */
@UnstableApi
final class ZxKeyframeTrackOutput implements TrackOutput {

  private static final String TAG = "ZX-KF";

  private static final int MODE_NATIVE = 0;
  private static final int MODE_FORCE_KEYFRAMES = 1;

  private TrackOutput delegate;

  private int mode = MODE_FORCE_KEYFRAMES;
  private boolean isAvc;
  private boolean isHevc;
  private boolean scanning;
  private boolean idrSeen;

  /** Last three scanned bytes; carries start-code prefixes across {@link #sampleData} calls. */
  private int p1 = -1;
  private int p2 = -1;
  private int p3 = -1;

  ZxKeyframeTrackOutput(TrackOutput delegate) {
    this.delegate = delegate;
  }

  /**
   * Points this wrapper at a new delegate for the same track. Detection state is preserved so
   * repeated {@link androidx.media3.extractor.ExtractorOutput#track} calls for one track id keep
   * a consistent view of the stream.
   */
  void reattachTo(TrackOutput newDelegate) {
    delegate = newDelegate;
  }

  @Override
  public void format(Format format) {
    @Nullable String mime = format.sampleMimeType;
    boolean avc = MimeTypes.VIDEO_H264.equals(mime);
    boolean hevc = MimeTypes.VIDEO_H265.equals(mime);
    if (avc != isAvc || hevc != isHevc) {
      isAvc = avc;
      isHevc = hevc;
      scanning = avc || hevc;
      idrSeen = false;
      p1 = -1;
      p2 = -1;
      p3 = -1;
      mode = MODE_FORCE_KEYFRAMES;
    }
    delegate.format(format);
  }

  @Override
  public void durationUs(long durationUs) {
    delegate.durationUs(durationUs);
  }

  @Override
  public void sampleData(ParsableByteArray data, int length, @SampleDataPart int sampleDataPart) {
    if (scanning && !idrSeen) {
      scanForIdr(data, length);
    }
    delegate.sampleData(data, length, sampleDataPart);
  }

  @Override
  public int sampleData(
      DataReader input, int length, boolean allowEndOfInput, @SampleDataPart int sampleDataPart)
      throws IOException {
    return delegate.sampleData(input, length, allowEndOfInput, sampleDataPart);
  }

  @Override
  public void sampleMetadata(
      long timeUs,
      @C.BufferFlags int flags,
      int size,
      int offset,
      @Nullable TrackOutput.CryptoData cryptoData) {
    p1 = -1;
    p2 = -1;
    p3 = -1;
    if (mode == MODE_FORCE_KEYFRAMES) {
      flags |= C.BUFFER_FLAG_KEY_FRAME;
    }
    delegate.sampleMetadata(timeUs, flags, size, offset, cryptoData);
  }

  private void onIdrSeen() {
    idrSeen = true;
    mode = MODE_NATIVE;
    Log.d(TAG, "IDR keyframes present, native passthrough");
  }

  private void scanForIdr(ParsableByteArray data, int length) {
    int position = data.getPosition();
    int end = position + length;
    byte[] buffer = data.getData();
    for (int i = position; i < end; i++) {
      int b = buffer[i] & 0xFF;
      if (p1 == 0 && p2 == 0 && p3 == 1) {
        if (isAvc) {
          if ((b & 0x1F) == 5) {
            onIdrSeen();
            return;
          }
        } else if (isHevc) {
          int type = (b >> 1) & 0x3F;
          if (type == 19 || type == 20) {
            onIdrSeen();
            return;
          }
        }
      }
      p1 = p2;
      p2 = p3;
      p3 = b;
    }
  }
}
