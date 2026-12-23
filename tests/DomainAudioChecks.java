import com.electronwill.nightconfig.core.CommentedConfig;
import com.mojang.blaze3d.audio.OggAudioStream;
import java.util.UUID;
import net.aaron.justpowers.client.sound.DomainMusic;
import net.aaron.justpowers.config.EffectConfig;
import net.aaron.justpowers.power.shrine.DomainTime;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC;
import static net.aaron.justpowers.power.shrine.DomainTime.SAMPLE_RATE;
import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.ALC10.*;
import static org.lwjgl.openal.SOFTLoopback.*;

/** Mix the actual soundtrack into memory. No Minecraft instance, speakers or microphone needed. */
final class DomainAudioChecks {
    static void run() throws Exception {
        var config=CommentedConfig.inMemory();
        EffectConfig.SPEC.correct(config);
        EffectConfig.SPEC.setConfig(config);
        try (var stream=new OggAudioStream(DomainAudioChecks.class.getResourceAsStream(
                "/assets/justpowers/sounds/malevolent_shrine.ogg"))) {
            DomainMusic.preload(stream);
        }
        long device=alcLoopbackOpenDeviceSOFT((CharSequence)null);
        PowerChecks.check(device!=0,"OpenAL Soft loopback device");
        long context=0;
        try {
            var caps=ALC.createCapabilities(device);
            context=alcCreateContext(device,new int[]{ALC_FREQUENCY,SAMPLE_RATE,
                    ALC_FORMAT_CHANNELS_SOFT,ALC_STEREO_SOFT,ALC_FORMAT_TYPE_SOFT,ALC_FLOAT_SOFT,0});
            PowerChecks.check(context!=0 && alcMakeContextCurrent(context),"loopback context");
            AL.createCapabilities(caps);
            long end=DomainTime.duration(1,0);
            DomainMusic.start(UUID.randomUUID(),1,end,0);
            PowerChecks.check(DomainMusic.valid(),"OpenAL source started");
            float intro=peak(device);
            System.out.println("Shrine intro peak in OpenAL loopback: "+intro);
            PowerChecks.check(intro>0.001F && DomainMusic.timestamp()>0,"audible intro without vanilla Music");
            EffectConfig.DOMAIN_MUSIC_VOLUME.set(0D);
            DomainMusic.follow(DomainMusic.timestamp(),end,1);
            PowerChecks.check(peak(device)<0.00001F,"independent domain mute");
            EffectConfig.DOMAIN_MUSIC_VOLUME.set(0.8D);
            DomainMusic.follow(DomainMusic.timestamp(),end,1);
            PowerChecks.check(peak(device)>0.001F,"domain volume restoration");
            alListenerf(AL_GAIN,0);
            PowerChecks.check(peak(device)<0.00001F,"master mute still applies");
            alListenerf(AL_GAIN,1);
            PowerChecks.check(peak(device)>0.001F,"master volume restoration");
            DomainMusic.stop();
            PowerChecks.check(!DomainMusic.valid() && peak(device)<0.00001F,"playback cleanup");
            checkSlashMix(device,end);
        } finally {
            DomainMusic.stop();
            alcMakeContextCurrent(0);
            if (context!=0) alcDestroyContext(context);
            alcCloseDevice(device);
        }
    }

    private static void checkSlashMix(long device,long end) throws Exception {
        // Start as a late observer. Compare the same time span with and without the slash source.
        float[] song=new float[4*SAMPLE_RATE];
        float[] mix=new float[song.length];
        DomainMusic.start(UUID.randomUUID(),1,end,9*DomainTime.SECOND);
        alcRenderSamplesSOFT(device,song,2*SAMPLE_RATE);
        DomainMusic.stop();
        peak(device);
        try (var stream=new OggAudioStream(DomainAudioChecks.class.getResourceAsStream(
                "/assets/justpowers/sounds/domain_slash.ogg"))) {
            DomainMusic.preloadSlashes(stream);
        }
        DomainMusic.start(UUID.randomUUID(),1,end,9*DomainTime.SECOND);
        alcRenderSamplesSOFT(device,mix,2*SAMPLE_RATE);
        double signal=0,delta=0,early=0;
        for (int i=0;i<mix.length;i++) {
            double diff=mix[i]-song[i];
            if (i<2*SAMPLE_RATE) early=Math.max(early,Math.abs(diff));
            else {
                signal+=song[i]*song[i];
                delta+=diff*diff;
            }
        }
        double ratio=Math.sqrt(delta/signal);
        System.out.println("Slash layer before strike: "+early+", RMS relative to song at 10-11 s: "+ratio);
        PowerChecks.check(early<0.0001,"no slashes during the buildup");
        PowerChecks.check(ratio>0.01 && ratio<0.5,"audible slash layer quieter than soundtrack");
        DomainMusic.stop();
        PowerChecks.check(peak(device)<0.00001F,"both sources stopped on interruption");
        DomainMusic.start(UUID.randomUUID(),1,end,59*DomainTime.SECOND);
        PowerChecks.check(peak(device)>0.001F && peak(device)<0.00001F,"music and slash cutoff at one minute");
        DomainMusic.stop();
    }

    private static float peak(long device) {
        float[] stereo=new float[SAMPLE_RATE*2];
        alcRenderSamplesSOFT(device,stereo,SAMPLE_RATE);
        float peak=0;
        // The mixer smooths gain changes over its first block.
        for (int i=stereo.length/4;i<stereo.length;i++) peak=Math.max(peak,Math.abs(stereo[i]));
        return peak;
    }
}
