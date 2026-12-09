package javax.sound.sampled;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public class AudioFormat {

    public static class Encoding {
        public static final Encoding PCM_SIGNED = new Encoding("PCM_SIGNED");
        public static final Encoding PCM_UNSIGNED = new Encoding("PCM_UNSIGNED");

        private final String name;

        public Encoding(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof Encoding)) return false;
            Encoding other = (Encoding) obj;
            return name != null ? name.equals(other.name) : other.name == null;
        }

        @Override
        public int hashCode() {
            return name != null ? name.hashCode() : 0;
        }
    }

    private final Encoding encoding;
    private final float sampleRate;
    private final int sampleSizeInBits;
    private final int channels;
    private final int frameSize;
    private final float frameRate;
    private final boolean bigEndian;
    private final Map<String, Object> properties;

    public AudioFormat(
        float sampleRate,
        int sampleSizeInBits,
        int channels,
        boolean signed,
        boolean bigEndian
    ) {
        this(
            signed ? Encoding.PCM_SIGNED : Encoding.PCM_UNSIGNED,
            sampleRate,
            sampleSizeInBits,
            channels,
            (channels == AudioSystem.NOT_SPECIFIED || sampleSizeInBits == AudioSystem.NOT_SPECIFIED)
                ? AudioSystem.NOT_SPECIFIED
                : ((sampleSizeInBits + 7) / 8) * channels,
            sampleRate,
            bigEndian,
            Collections.emptyMap()
        );
    }

    public AudioFormat(
        Encoding encoding,
        float sampleRate,
        int sampleSizeInBits,
        int channels,
        int frameSize,
        float frameRate,
        boolean bigEndian,
        Map<String, Object> properties
    ) {
        this.encoding = encoding;
        this.sampleRate = sampleRate;
        this.sampleSizeInBits = sampleSizeInBits;
        this.channels = channels;
        this.frameSize = frameSize;
        this.frameRate = frameRate;
        this.bigEndian = bigEndian;
        this.properties = properties == null
            ? Collections.emptyMap()
            : Collections.unmodifiableMap(new HashMap<>(properties));
    }

    public Encoding getEncoding() {
        return encoding;
    }

    public float getSampleRate() {
        return sampleRate;
    }

    public int getSampleSizeInBits() {
        return sampleSizeInBits;
    }

    public int getChannels() {
        return channels;
    }

    public int getFrameSize() {
        return frameSize;
    }

    public float getFrameRate() {
        return frameRate;
    }

    public boolean isBigEndian() {
        return bigEndian;
    }

    public Map<String, Object> properties() {
        return properties;
    }
}
