import com.mojang.blaze3d.audio.OggAudioStream;
import io.netty.buffer.Unpooled;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import com.electronwill.nightconfig.core.CommentedConfig;
import net.aaron.justpowers.client.shrine.DomainSlash;
import net.aaron.justpowers.config.ShrineConfig;
import net.aaron.justpowers.power.shrine.DomainTerrain;
import net.minecraft.core.BlockPos;
import net.aaron.justpowers.network.DomainSync;
import net.aaron.justpowers.client.sound.DomainMusic;
import net.aaron.justpowers.power.shrine.DomainSkill;
import net.aaron.justpowers.power.shrine.DomainManager.Pulse;
import net.aaron.justpowers.power.shrine.ShrinePower;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.loading.json.raw.Model;
import software.bernie.geckolib.loading.object.BakedModelFactory;
import software.bernie.geckolib.loading.object.GeometryTree;
import software.bernie.geckolib.util.JsonUtil;
import static net.aaron.justpowers.power.shrine.DomainTime.*;

final class DomainChecks {
    static void run() throws Exception {
        DomainSkill skill = (DomainSkill)new ShrinePower().skills().ultimate();
        long end = skill.profile(1).durationNanos();
        PowerChecks.check(end==60*SECOND && skill.radiusLimit()==150 && skill.defaultRadius()==30,"level one");
        balance(skill);
        terrain();
        slashes();
        PowerChecks.check(skill.profile(2).durationNanos()==0,"level two has no assigned duration");
        PowerChecks.check(duration(2,72000)==72*SECOND,"future duration override");
        PowerChecks.check(skill.profile(3).durationNanos()==FULL,"full duration");
        PowerChecks.check(startDelay(46_000_000L,6,35)==61_000_000L,"transit, setup and device queue");
        PowerChecks.check(startDelay(2_000_000L,1,45)==46_500_000L,"local device latency exceeds round trip");
        PowerChecks.check(startDelay(900_000_000L,Integer.MAX_VALUE,Integer.MAX_VALUE)==300_000_000L,
                "untrusted startup delay is bounded");
        PowerChecks.check(startDelay(0,-100,-100)==0 && startDelay(SECOND+1,200,200)==0,
                "negative and stale timing inputs cannot advance a hit");
        PowerChecks.check(stage(2*SECOND,end)==Stage.ATMOSPHERE,"atmosphere");
        PowerChecks.check(stage(5*SECOND,end)==Stage.MANIFESTATION,"manifestation");
        PowerChecks.check(stage(8*SECOND,end)==Stage.REVEAL,"title");
        PowerChecks.check(stage(FIRST-1,end)==Stage.STILLNESS,"pre-impact");
        int interval=skill.profile(1).mobHitIntervalMillis();
        for (long length:new long[]{end,FULL}) {
            PowerChecks.check(!destructive(FIRST-1,length) && damagePulse(FIRST-1,length,interval)==-1,"no early slash");
            PowerChecks.check(stage(FIRST,length)==Stage.ACTIVE && damagePulse(FIRST,length,interval)==0,"first strike");
            PowerChecks.check(stage(length-5*SECOND,length)==Stage.SURGE,"end surge");
            PowerChecks.check(stage(length-2*SECOND,length)==Stage.FINISH,"finishing shock");
            PowerChecks.check(destructive(length-1,length) && !destructive(length,length),"end cutoff");
            PowerChecks.check(damagePulse(length,length,interval)==-1 && stage(length,length)==Stage.ENDED,"no late damage");
        }
        damageSchedule(skill);
        var sync=new DomainSync(UUID.randomUUID(),UUID.randomUUID(),ResourceLocation.parse("minecraft:overworld"),
                new Vec3(1,2,3),25,150,1,end,15*SECOND,FIRST,25,0.8F);
        FriendlyByteBuf buf=new FriendlyByteBuf(Unpooled.buffer());
        sync.write(buf);
        PowerChecks.check(sync.equals(DomainSync.read(buf)) && !buf.isReadable(),"late-join snapshot");
        buf.release();
        String assets="/assets/justpowers/";
        try (var file=DomainChecks.class.getResourceAsStream(assets+"sounds/malevolent_shrine.ogg");
             var audio=new OggAudioStream(file)) {
            var samples=audio.readAll();
            int frames=samples.remaining()/4;
            System.out.println("Decoded "+frames+" frames, "+audio.getFormat());
            PowerChecks.check(audio.getFormat().getSampleRate()==SAMPLE_RATE && audio.getFormat().getChannels()==2,
                    "44.1 kHz stereo");
            PowerChecks.check(frames==FRAMES,"Minecraft Vorbis decoder length");
            var minute=DomainMusic.prepare(samples,1,end);
            PowerChecks.check(minute.remaining()==60*4*SAMPLE_RATE,"level one clip ends exactly at 60 s");
            int boundary=58*4*SAMPLE_RATE;
            PowerChecks.check(minute.duplicate().limit(boundary).equals(samples.duplicate().limit(boundary)),
                    "intro and first 58 seconds unchanged");
            PowerChecks.check(minute.getShort(minute.limit()-2)==0,"level one fades to zero");
            PowerChecks.check(DomainMusic.prepare(samples,3,FULL).equals(samples),"full track, unmodified ending");
        }
        DomainAudioChecks.run();
        try (var reader=new InputStreamReader(DomainChecks.class.getResourceAsStream(
                assets+"geo/malevolent_shrine.geo.json"),StandardCharsets.UTF_8)) {
            Model model=JsonUtil.GEO_GSON.fromJson(reader,Model.class);
            var baked=BakedModelFactory.DEFAULT_FACTORY.constructGeoModel(GeometryTree.fromModel(model));
            int cubes=baked.topLevelBones().stream().mapToInt(b->b.getCubes().size()).sum();
            PowerChecks.check(cubes>2000 && baked.topLevelBones().stream().anyMatch(b->b.getName().equals("teeth")),
                    "GeckoLib model and animation targets");
            for (var bone:baked.topLevelBones()) for (var cube:bone.getCubes())
                for (var face:cube.quads()) if (face!=null) for (var v:face.vertices()) {
                    if (!v.position().isFinite() || !(v.texU()>=0 && v.texU()<=1 && v.texV()>=0 && v.texV()<=1))
                        throw new AssertionError("Invalid model vertex in "+bone.getName());
                }
            System.out.println("GeckoLib baked "+cubes+" cubes across "+baked.topLevelBones().size()+" groups");
        }
        PowerChecks.check(DomainChecks.class.getResource(assets+"textures/entity/malevolent_shrine.png")!=null,
                "shrine texture");
    }

    private static void damageSchedule(DomainSkill skill) {
        var profile=skill.profile(1);
        PowerChecks.check(profile.mobHitIntervalMillis()==100 && profile.damage()==6,"mob hit defaults");
        var before=Pulse.at(FIRST-1,profile);
        var first=Pulse.at(FIRST,profile);
        PowerChecks.check(first.hits(Chicken.class,before) && first.hits(Pig.class,before),"farm animals");
        PowerChecks.check(first.hits(Villager.class,before) && first.hits(Wolf.class,before)
                && first.hits(Zombie.class,before),"passive, neutral and hostile mob types");
        PowerChecks.check(!first.hits(ArmorStand.class,before),"armor stands are not mobs");
        var second=Pulse.at(FIRST+100_000_000L,profile);
        PowerChecks.check(!Pulse.at(FIRST+99_999_999L,profile).hits(Pig.class,first)
                && second.hits(Pig.class,first) && !second.hits(Player.class,first),"second mob strike only");
        var delayed=Pulse.at(FIRST+850_000_000L,profile);
        PowerChecks.check(delayed.hits(Zombie.class,second) && !delayed.hits(Zombie.class,delayed),
                "no replay of missed pulses after a stall");
        int mobs=0,players=0;
        var previous=before;
        for (long now=0; now<=profile.durationNanos(); now+=50_000_000L) {
            var current=Pulse.at(now,profile);
            if (current.hits(Pig.class,previous)) mobs++;
            if (current.hits(Player.class,previous)) players++;
            previous=current;
        }
        PowerChecks.check(mobs==500 && players==50,"500 mob and 50 PvP opportunities at 20 TPS");
        ShrineConfig.MOB_HIT_INTERVAL.set(250);
        var slower=skill.profile(1);
        PowerChecks.check(!Pulse.at(FIRST+200_000_000L,slower).hits(Chicken.class,first)
                && Pulse.at(FIRST+250_000_000L,slower).hits(Chicken.class,first)
                && profile.mobHitIntervalMillis()==100,"configured cadence and per-cast snapshot");
        ShrineConfig.MOB_HIT_INTERVAL.set(100);
    }

    private static void balance(DomainSkill skill) {
        var old=CommentedConfig.inMemory();
        old.set("cathedral.range",30D);
        old.set("domain.destructionIntervalMs",100);
        old.set("domain.blocksPerBurst",36);
        old.set("domain.terrainDamage",false);
        ShrineConfig.SPEC.correct(old);
        ShrineConfig.SPEC.setConfig(old);
        ShrineConfig.upgradeDefaults();
        PowerChecks.check(skill.profile(1).radius()==150 && skill.profile(1).intervalMillis()==50
                && ShrineConfig.BUDGET.get()==160,"old world gets faster 150-block domain");
        PowerChecks.check(!skill.damagesTerrain() && skill.profile(1).mobHitIntervalMillis()==100,
                "faster mob damage applies with terrain damage disabled on old saves");
        ShrineConfig.CATHEDRAL.range().set(30D);
        ShrineConfig.upgradeDefaults();
        PowerChecks.check(skill.radiusLimit()==30,"upgrade runs once");
        var custom=CommentedConfig.inMemory();
        custom.set("cathedral.range",12D);
        custom.set("domain.blocksPerBurst",10);
        custom.set("domain.destructionIntervalMs",250);
        ShrineConfig.SPEC.correct(custom);
        ShrineConfig.SPEC.setConfig(custom);
        ShrineConfig.upgradeDefaults();
        PowerChecks.check(skill.defaultRadius()==12 && skill.radiusLimit()==12 && ShrineConfig.BUDGET.get()==10
                && skill.profile(1).intervalMillis()==250,"custom world limits retained");
        var defaults=CommentedConfig.inMemory();
        defaults.set("cathedral.range",151D);
        ShrineConfig.SPEC.correct(defaults);
        ShrineConfig.SPEC.setConfig(defaults);
        PowerChecks.check(skill.profile(1).radius()==150,"server cap");
    }

    private static void terrain() {
        var sweep=new DomainTerrain(new Vec3(0.5,64,0.5),150);
        PowerChecks.check(!sweep.contains(new BlockPos(0,63,0)) && !sweep.contains(new BlockPos(30,60,30)),
                "casting floor and underground protected");
        PowerChecks.check(sweep.contains(new BlockPos(0,64,0)) && sweep.contains(new BlockPos(149,64,0))
                && !sweep.contains(new BlockPos(150,64,0)),"above floor and within sphere");
        PowerChecks.check(sweep.ceiling(0,0)==213 && sweep.ceiling(151,0)<64,"vertical limits");
        var slab=new DomainTerrain(new Vec3(-0.24,-16.5,-0.75),30);
        PowerChecks.check(!slab.contains(new BlockPos(-1,-17,-1)) && slab.contains(new BlockPos(-1,-16,-1)),
                "slabs below zero");
        int columns=0;
        for (int x=-150;x<=150;x++) for (int z=-150;z<=150;z++) {
            int top=sweep.ceiling(x,z);
            if (top>=64) columns++;
            if (sweep.contains(new BlockPos(x,63,z)) || sweep.contains(new BlockPos(x,top+1,z))
                    || (top>=64 && !sweep.contains(new BlockPos(x,top,z))))
                throw new AssertionError("Unsafe column "+x+","+z);
        }
        PowerChecks.check(columns>70_000 && columns<71_000,"all max-radius column boundaries");
    }

    private static void slashes() {
        boolean red=false, black=false, shortCut=false, longCut=false;
        for (int i=0;i<360;i++) {
            DomainSlash cut=DomainSlash.sample(42,i,0);
            red|=cut.color()==DomainSlash.RED;
            black|=cut.color()==DomainSlash.BLACK;
            shortCut|=cut.length(150)<3;
            longCut|=cut.length(150)>30;
            int duration=cut.frames();
            if ((duration!=3 && duration!=4) || cut.color()==cut.edge() || cut.tail()>=cut.tip()
                    || cut.bits()==DomainSlash.sample(42,i,duration).bits())
                throw new AssertionError("Invalid slash "+i);
        }
        PowerChecks.check(red && black && shortCut && longCut,"variable red and black strokes");
        for (int i=0;i<2;i++) {
            DomainSlash first=DomainSlash.sample(42,i,0);
            DomainSlash last=DomainSlash.sample(42,i,first.frames()-1);
            PowerChecks.check(first.frames()==3+i && first.bits()==last.bits()
                    && first.tip()<last.tip() && first.tail()<last.tail(),"sweep lifetime "+first.frames());
        }
    }
}
