package io.github.anilbeesetti.nextlib.media3ext.hlsfix;

import android.net.Uri;
import androidx.annotation.Nullable;
import androidx.media3.common.C;
import androidx.media3.common.Format;
import androidx.media3.common.util.UnstableApi;
import com.google.errorprone.annotations.CanIgnoreReturnValue;
import androidx.media3.extractor.ExtractorInput;
import androidx.media3.exoplayer.hls.DefaultHlsExtractorFactory;
import androidx.media3.exoplayer.hls.HlsExtractorFactory;
import androidx.media3.exoplayer.hls.HlsMediaChunkExtractor;
import androidx.media3.exoplayer.analytics.PlayerId;
import androidx.media3.extractor.text.SubtitleParser;
import androidx.media3.common.util.TimestampAdjuster;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * An {@link HlsExtractorFactory} that makes HLS MPEG-TS streams without intra (IDR) keyframes
 * playable in ExoPlayer.
 *
 * <p>Many IPTV origin streams are encoded in intra-refresh mode: video access units carry no IDR
 * NAL units at all. ExoPlayer's {@code SampleQueue} drops every sample that does not carry
 * {@link C#BUFFER_FLAG_KEY_FRAME} (before the first keyframe and across splices), so such streams
 * play audio with a permanently black video frame. This factory wraps the default extractor chain
 * and force-marks its samples as keyframes until the first IDR NAL unit is seen; streams that
 * never emit IDRs are therefore consumed like any other stream, with no start-up delay. Streams
 * with real keyframes switch to a fully inert passthrough right after the first IDR.
 *
 * <p>Streams with real keyframes are detected during the same window and from then on pass
 * through completely unmodified, so normal channels keep their exact original behaviour
 * (keyframe-aligned seeking, splice handling, decoder sync hints).
 *
 * <p>Usage: attach to the media source that loads the TS segments.
 * <pre>{@code
 * HlsMediaSource source = new HlsMediaSource.Factory(dataSourceFactory)
 *     .setExtractorFactory(new ZxKeyframeHlsExtractorFactory())
 *     .createMediaSource(mediaItem);
 * }</pre>
 */
@UnstableApi
public final class ZxKeyframeHlsExtractorFactory implements HlsExtractorFactory {

  private final DefaultHlsExtractorFactory delegate = new DefaultHlsExtractorFactory();

  @Override
  public HlsMediaChunkExtractor createExtractor(
      Uri uri,
      Format format,
      @Nullable List<Format> muxedCaptionFormats,
      TimestampAdjuster timestampAdjuster,
      Map<String, List<String>> responseHeaders,
      ExtractorInput sniffingExtractorInput,
      PlayerId playerId)
      throws IOException {
    return new ZxKeyframeChunkExtractor(
        delegate.createExtractor(
            uri,
            format,
            muxedCaptionFormats,
            timestampAdjuster,
            responseHeaders,
            sniffingExtractorInput,
            playerId));
  }

  @CanIgnoreReturnValue
  @Override
  public HlsExtractorFactory setSubtitleParserFactory(
      SubtitleParser.Factory subtitleParserFactory) {
    delegate.setSubtitleParserFactory(subtitleParserFactory);
    return this;
  }

  @CanIgnoreReturnValue
  @Override
  public HlsExtractorFactory experimentalParseSubtitlesDuringExtraction(
      boolean parseSubtitlesDuringExtraction) {
    delegate.experimentalParseSubtitlesDuringExtraction(parseSubtitlesDuringExtraction);
    return this;
  }

  @CanIgnoreReturnValue
  @Override
  public HlsExtractorFactory experimentalSetCodecsToParseWithinGopSampleDependencies(
      @C.VideoCodecFlags int codecsToParseWithinGopSampleDependencies) {
    delegate.experimentalSetCodecsToParseWithinGopSampleDependencies(
        codecsToParseWithinGopSampleDependencies);
    return this;
  }

  @Override
  public Format getOutputTextFormat(Format sourceFormat) {
    return delegate.getOutputTextFormat(sourceFormat);
  }
}
