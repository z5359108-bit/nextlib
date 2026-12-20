package io.github.anilbeesetti.nextlib.media3ext.hlsfix;

import androidx.media3.common.util.UnstableApi;
import androidx.media3.extractor.ExtractorInput;
import androidx.media3.extractor.ExtractorOutput;
import androidx.media3.exoplayer.hls.HlsMediaChunkExtractor;
import java.io.IOException;

/**
 * Wraps an {@link HlsMediaChunkExtractor} so its video track outputs go through
 * {@link ZxKeyframeTrackOutput}. Everything else is a pure forwarding delegation; the delegate
 * keeps full control of subtitle parsing, sniffing and reuse semantics.
 */
@UnstableApi
final class ZxKeyframeChunkExtractor implements HlsMediaChunkExtractor {

  private final HlsMediaChunkExtractor delegate;

  ZxKeyframeChunkExtractor(HlsMediaChunkExtractor delegate) {
    this.delegate = delegate;
  }

  @Override
  public void init(ExtractorOutput extractorOutput) {
    delegate.init(new ZxKeyframeExtractorOutput(extractorOutput));
  }

  @Override
  public boolean read(ExtractorInput extractorInput) throws IOException {
    return delegate.read(extractorInput);
  }

  @Override
  public boolean isPackedAudioExtractor() {
    return delegate.isPackedAudioExtractor();
  }

  @Override
  public boolean isReusable() {
    return delegate.isReusable();
  }

  @Override
  public HlsMediaChunkExtractor recreate() {
    return new ZxKeyframeChunkExtractor(delegate.recreate());
  }

  @Override
  public void onTruncatedSegmentParsed() {
    delegate.onTruncatedSegmentParsed();
  }
}
