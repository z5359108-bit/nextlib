package io.github.anilbeesetti.nextlib.media3ext.hlsfix;

import androidx.media3.common.C;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.extractor.ExtractorOutput;
import androidx.media3.extractor.SeekMap;
import androidx.media3.extractor.TrackOutput;
import android.util.SparseArray;

/**
 * Wraps the {@link ExtractorOutput} of an HLS media chunk extractor so that every video track
 * output is routed through {@link ZxKeyframeTrackOutput}. Audio, text and metadata tracks are
 * forwarded untouched. Track wrappers are cached by id because extractors request the same
 * {@link TrackOutput} repeatedly and the keyframe-detection state must survive those calls.
 */
@UnstableApi
final class ZxKeyframeExtractorOutput implements ExtractorOutput {

  private final ExtractorOutput delegate;
  private final SparseArray<TrackOutput> wrappedTracks = new SparseArray<>();

  ZxKeyframeExtractorOutput(ExtractorOutput delegate) {
    this.delegate = delegate;
  }

  @Override
  public TrackOutput track(int id, @C.TrackType int type) {
    TrackOutput inner = delegate.track(id, type);
    if (type != C.TRACK_TYPE_VIDEO) {
      return inner;
    }
    TrackOutput wrapped = wrappedTracks.get(id);
    if (wrapped == null) {
      wrapped = new ZxKeyframeTrackOutput(inner);
      wrappedTracks.put(id, wrapped);
    } else if (wrapped instanceof ZxKeyframeTrackOutput) {
      ((ZxKeyframeTrackOutput) wrapped).reattachTo(inner);
    }
    return wrapped;
  }

  @Override
  public void endTracks() {
    delegate.endTracks();
  }

  @Override
  public void seekMap(SeekMap seekMap) {
    delegate.seekMap(seekMap);
  }
}
