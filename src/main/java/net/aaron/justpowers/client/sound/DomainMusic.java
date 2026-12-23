package net.aaron.justpowers.client.sound;

import com.mojang.blaze3d.audio.OggAudioStream;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;
import java.util.UUID;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.config.EffectConfig;
import net.aaron.justpowers.power.shrine.DomainTime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.SOFTSourceLatency;
import org.slf4j.Logger;

import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.AL11.AL_SAMPLE_OFFSET;

/** Two sample-aligned, non-looping OpenAL sources. Minecraft controls listener gain. */
@Mod.EventBusSubscriber(modid=JustPowers.ID,value=Dist.CLIENT,bus=Mod.EventBusSubscriber.Bus.MOD)
public final class DomainMusic {
    private static final Logger LOG = LogUtils.getLogger();
    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath(
            JustPowers.ID,"sounds/malevolent_shrine.ogg");
    private static final ResourceLocation SLASHES = ResourceLocation.fromNamespaceAndPath(
            JustPowers.ID,"sounds/domain_slash.ogg");
    private static final float SLASH_GAIN = 0.2F;
    private static ByteBuffer pcm;
    private static ByteBuffer firstMinute;
    private static ByteBuffer slashPcm, slashMinute;
    private static UUID owner;
    private static long context;
    private static final Voice music=new Voice();
    private static final Voice slashes=new Voice();
    private static long lastSeek, started;
    private static final double[] cursor = new double[2];
    private static double latency;
    private static boolean ducking, disableDuck;
    private static float previousDuck = 1;

    @SubscribeEvent
    public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            stop();
            pcm=null;
            firstMinute=null;
            slashPcm=slashMinute=null;
            try (var stream = new OggAudioStream(resources.open(FILE))) {
                preload(stream);
            } catch (Exception e) {
                LOG.error("Could not preload the domain soundtrack",e);
            }
            try (var stream = new OggAudioStream(resources.open(SLASHES))) {
                preloadSlashes(stream);
            } catch (Exception e) {
                LOG.error("Could not preload the domain slash layer",e);
            }
        });
    }

    public static void preload(OggAudioStream stream) throws IOException {
        ByteBuffer data = stream.readAll();
        if (stream.getFormat().getChannels()!=2 || stream.getFormat().getSampleRate()!=DomainTime.SAMPLE_RATE
                || Math.abs(data.remaining()/4-DomainTime.FRAMES)>2048)
            throw new IllegalArgumentException("Unexpected domain track format or duration");
        firstMinute=prepare(data,1,DomainTime.duration(1,0));
        pcm=data;
    }

    public static void preloadSlashes(OggAudioStream stream) throws IOException {
        ByteBuffer data=stream.readAll();
        if (stream.getFormat().getChannels()!=2 || stream.getFormat().getSampleRate()!=DomainTime.SAMPLE_RATE
                || data.remaining()<4) throw new IOException("Expected 44.1 kHz stereo slash audio");
        slashMinute=prepareSlashes(data,DomainTime.duration(1,0));
        slashPcm=data;
    }

    /** Silence until the exact first-strike sample. Longer future levels can repeat the effects bed. */
    public static ByteBuffer prepareSlashes(ByteBuffer data,long duration) {
        if (data.remaining()<4) throw new IllegalArgumentException("Empty slash audio");
        int frames=(int)Math.round(duration*(double)DomainTime.SAMPLE_RATE/DomainTime.SECOND);
        ByteBuffer out=ByteBuffer.allocateDirect(frames*4).order(ByteOrder.nativeOrder());
        int first=(int)(DomainTime.FIRST*DomainTime.SAMPLE_RATE/DomainTime.SECOND);
        out.position(Math.min(first,frames)*4);
        while (out.hasRemaining()) {
            ByteBuffer part=data.slice();
            part.limit(Math.min(out.remaining(),part.remaining()));
            out.put(part);
        }
        return fade(out.flip());
    }

    /** Original stereo timing, a hard sample limit and a fade even if the renderer stalls. */
    public static ByteBuffer prepare(ByteBuffer data,int level,long duration) {
        int frames=(int)Math.min(data.remaining()/4,Math.round(duration*(double)DomainTime.SAMPLE_RATE/DomainTime.SECOND));
        ByteBuffer samples=data.duplicate().order(ByteOrder.nativeOrder());
        samples.limit(frames*4);
        if (level==3) return samples;
        ByteBuffer copy=ByteBuffer.allocateDirect(samples.remaining()).order(ByteOrder.nativeOrder());
        return fade(copy.put(samples).flip());
    }

    private static ByteBuffer fade(ByteBuffer copy) {
        int bytes=Math.min(copy.limit(),2*DomainTime.SAMPLE_RATE*4);
        for (int i=copy.limit()-bytes;i<copy.limit();i+=2)
            copy.putShort(i,(short)(copy.getShort(i)*((copy.limit()-i)/(double)bytes)));
        return copy;
    }

    private static final class Voice {
        int source, buffer;

        void upload(ByteBuffer samples) {
            buffer=alGenBuffers();
            if (buffer==0) throw new IllegalStateException("No available audio buffer");
            alBufferData(buffer,AL_FORMAT_STEREO16,samples,DomainTime.SAMPLE_RATE);
            source=alGenSources();
            if (source==0) throw new IllegalStateException("No available audio source");
            alSourcei(source,AL_BUFFER,buffer);
            alSourcei(source,AL_SOURCE_RELATIVE,AL_TRUE);
            alSourcei(source,AL_LOOPING,AL_FALSE);
            alSourcef(source,AL_PITCH,1);
        }

        void release() {
            if (context!=0 && ALC10.alcGetCurrentContext()==context) {
                if (source!=0 && alIsSource(source) && alGetSourcei(source,AL_BUFFER)==buffer) {
                    alSourceStop(source);
                    alDeleteSources(source);
                }
                if (buffer!=0 && alIsBuffer(buffer)) alDeleteBuffers(buffer);
            }
            source=buffer=0;
        }
    }

    public static void start(UUID session,int level,long duration,long elapsed) {
        if (session.equals(owner) && valid()) return;
        stop();
        if (pcm==null || elapsed>=duration) return;
        try {
            context=ALC10.alcGetCurrentContext();
            if (context==0) return;
            music.upload(level==1 ? firstMinute : prepare(pcm,level,duration));
            if (slashPcm!=null) {
                try {
                    slashes.upload(level==1 ? slashMinute : prepareSlashes(slashPcm,duration));
                } catch (RuntimeException ex) {
                    slashes.release();
                    LOG.warn("Playing Shrine without the slash layer",ex);
                }
            }
            volume(1);
            if (elapsed>0) seek(elapsed,duration);
            if (slashes.source!=0) alSourcePlayv(new int[]{music.source,slashes.source});
            else alSourcePlay(music.source);
            owner=session;
            started=lastSeek=System.nanoTime();
            if (alGetSourcei(music.source,AL_SOURCE_STATE)!=AL_PLAYING) throw new IllegalStateException("Audio did not start");
            timestamp();
            LOG.debug("Shrine soundtrack started at {} ms, volume {}, master {}",
                    elapsed/1_000_000L,alGetSourcef(music.source,AL_GAIN),alGetListenerf(AL_GAIN));
        } catch (RuntimeException e) {
            LOG.warn("Domain soundtrack unavailable",e);
            stop();
        }
    }

    public static boolean valid() {
        return music.source!=0 && context!=0 && ALC10.alcGetCurrentContext()==context && alIsSource(music.source)
                && alGetSourcei(music.source,AL_BUFFER)==music.buffer;
    }

    /** Audible cursor in ns, compensating for the output queue when OpenAL Soft supplies it. */
    public static long timestamp() {
        if (!valid()) return -1;
        if (AL.getCapabilities().AL_SOFT_source_latency) {
            SOFTSourceLatency.alGetSourcedvSOFT(music.source,SOFTSourceLatency.AL_SEC_OFFSET_LATENCY_SOFT,cursor);
            latency=Mth.clamp(cursor[1],0,0.25);
            return Math.max(0,(long)((cursor[0]-latency)*DomainTime.SECOND));
        }
        return alGetSourcei(music.source,AL_SAMPLE_OFFSET)*DomainTime.SECOND/DomainTime.SAMPLE_RATE;
    }

    public static int startupMillis() { return (int)Math.round(latency*1000); }

    private static void seek(long time,long duration) {
        long position=Math.max(0,Math.min(duration-1,time+(long)(latency*DomainTime.SECOND)));
        int frame=(int)(position*DomainTime.SAMPLE_RATE/DomainTime.SECOND);
        alSourcei(music.source,AL_SAMPLE_OFFSET,frame);
        if (slashes.source!=0) alSourcei(slashes.source,AL_SAMPLE_OFFSET,frame);
        lastSeek=System.nanoTime();
    }

    private static void volume(float fraction) {
        // Master volume is already applied once by Minecraft on the OpenAL listener.
        float gain=EffectConfig.DOMAIN_MUSIC_VOLUME.get().floatValue()*fraction;
        alSourcef(music.source,AL_GAIN,gain);
        if (slashes.source!=0) alSourcef(slashes.source,AL_GAIN,gain*SLASH_GAIN);
    }

    public static void follow(long elapsed,long duration,float strength) {
        if (!valid()) return;
        volume(strength);
        long now=System.nanoTime();
        if (now-started<350_000_000L || now-lastSeek<600_000_000L) return;
        long desired=elapsed+EffectConfig.OFFSET.get()*1_000_000L;
        long cursor=timestamp();
        if (cursor>=0 && Math.abs(cursor-desired)>32_000_000L && elapsed<duration-500_000_000L
                && alGetSourcei(music.source,AL_SOURCE_STATE)==AL_PLAYING) seek(desired,duration);
    }

    /** Temporarily attenuate only Minecraft's own playing channels, including newly started sounds. */
    public static void duck(float gain) {
        if (disableDuck || (!ducking && gain>=1)) return;
        try {
            var mc=Minecraft.getInstance();
            SoundManager manager=mc.getSoundManager();
            SoundEngine engine=ObfuscationReflectionHelper.getPrivateValue(SoundManager.class,manager,"f_120349_");
            Map<SoundInstance,ChannelAccess.ChannelHandle> voices=ObfuscationReflectionHelper.getPrivateValue(
                    SoundEngine.class,engine,"f_120226_");
            voices.forEach((sound,handle)->{
                if (sound.getSource()==SoundSource.MASTER) return;
                float original=Mth.clamp(sound.getVolume()*mc.options.getSoundSourceVolume(sound.getSource()),0,1);
                float factor=sound.getSource()==SoundSource.MUSIC && gain<1 ? Math.min(gain,0.04F) : gain;
                handle.execute(channel->channel.setVolume(original*factor));
            });
            ducking=gain<1;
            previousDuck=gain;
        } catch (RuntimeException ex) {
            disableDuck=true;
            LOG.warn("Cannot adjust in-game sound channels",ex);
            if (previousDuck<1) Minecraft.getInstance().getSoundManager().updateSourceVolume(SoundSource.PLAYERS,1);
        }
    }

    public static void stop() {
        duck(1);
        music.release();
        slashes.release();
        owner=null;
        context=0;
        latency=0;
    }
}
