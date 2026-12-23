import com.electronwill.nightconfig.core.CommentedConfig;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.aaron.justpowers.JustPowers;
import net.aaron.justpowers.config.ShrineConfig;
import net.aaron.justpowers.data.PowerData;
import net.aaron.justpowers.network.Effect;
import net.aaron.justpowers.power.PowerRegistry;
import net.aaron.justpowers.power.shrine.ShrinePower;
import net.aaron.justpowers.skill.SkillSet;
import net.aaron.justpowers.skill.Targets;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class PowerChecks {
    private static int assertions;

    public static void main(String[] args) throws Exception {
        var config = CommentedConfig.inMemory();
        ShrineConfig.SPEC.correct(config);
        ShrineConfig.SPEC.setConfig(config);
        var shrine = JustPowers.POWERS.find(ResourceLocation.parse("justpowers:shrine")).orElseThrow();
        var skills = shrine.skills();
        check(skills.active().size()==5 && skills.passives().size()==1, "skill slots");
        check(skills.findManual(skills.passives().get(0).id()).isEmpty(), "manual passive");
        check(skills.findManual(shrine.id()).isEmpty(), "unknown skill");
        reject(() -> new PowerRegistry(shrine, new ShrinePower()));
        reject(() -> new SkillSet(List.of(), skills.ultimate(), List.of()));
        reject(() -> new SkillSet(skills.active(), skills.ultimate(), List.of(skills.ultimate())));
        var tag = new CompoundTag();
        var first = new PowerData(tag);
        var other = new PowerData(new CompoundTag());
        first.equip(shrine);
        other.equip(shrine);
        check(first.maximum()==1000 && first.energy()==1000,"starting energy");
        first.setEnergy(-7);
        check(first.energy()==0 && other.energy()==1000,"clamp and player isolation");
        first.setEnergy(2001);
        check(first.energy()==1000,"maximum");
        var arc = skills.manual(0);
        check(arc.damagesTerrain() && arc.id().equals(ResourceLocation.parse("justpowers:shrine/arc")),
                "Dismantle retains the original first skill ID");
        ShrineConfig.ARC_BREAK.set(false);
        check(!arc.damagesTerrain() && skills.ultimate().damagesTerrain(),"independent terrain toggles");
        ShrineConfig.ARC_BREAK.set(true);
        first.commit(arc,100);
        check(first.energy()==950 && first.remaining(arc.id(),100)==40,"successful cast");
        check(first.remaining(skills.ultimate().id(),100)==0,"independent timers");
        check(first.snapshot(113).getCompound("cooldowns").getInt(arc.id().toString())==27,"network snapshot");
        first.equip(null);
        check(first.power()==null && first.snapshot(113).isEmpty(),"removed");
        first.equip(shrine);
        var restored = new PowerData(tag.copy());
        check(restored.power()==shrine && restored.energy()==950 && restored.remaining(arc.id(),120)==20,"saved pool");
        for (int t=101; t<=160; t++) restored.tick(t);
        check(restored.energy()==950 && restored.remaining(arc.id(),160)==0,"delay and expiry");
        for (int t=161; t<=180; t++) restored.tick(t);
        check(restored.energy()==965,"exact fractional regeneration");
        restored.commit(skills.ultimate(),180);
        check(restored.energy()==165 && restored.remaining(skills.ultimate().id(),180)==2400,"ultimate");
        restored.resetCooldowns();
        check(restored.remaining(skills.ultimate().id(),181)==0,"reset");
        other.reward(25);
        other.commit(skills.manual(1),200);
        other.tick(201);
        check(other.energy()==925,"instant kill reward at full energy");
        other.tick(202);
        check(other.energy()==925,"no repeated kill reward");
        check(Targets.inCone(new Vec3(0,0,1),new Vec3(1,0,4),0.8),"forward target");
        check(!Targets.inCone(new Vec3(0,0,1),new Vec3(0,0,-1),0.8),"behind caster");
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        var cue = new Effect(arc.id(), UUID.randomUUID(),new Vec3(20,5,100),new Vec3(0,0,1),3,12);
        cue.write(buf);
        check(cue.equals(Effect.read(buf)) && !buf.isReadable(),"effect packet round trip");
        buf.release();
        try (var reader = new InputStreamReader(PowerChecks.class.getResourceAsStream(
                "/assets/justpowers/lang/en_us.json"), StandardCharsets.UTF_8)) {
            var lang = JsonParser.parseReader(reader).getAsJsonObject();
            try (var types=new InputStreamReader(PowerChecks.class.getResourceAsStream(
                    "/data/minecraft/tags/damage_type/bypasses_cooldown.json"),StandardCharsets.UTF_8);
                 var domain=new InputStreamReader(PowerChecks.class.getResourceAsStream(
                         "/data/justpowers/damage_type/malevolent_shrine.json"),StandardCharsets.UTF_8)) {
                var tag=JsonParser.parseReader(types).getAsJsonObject();
                var entries=tag.getAsJsonArray("values").asList().stream().map(v->v.getAsString()).toList();
                check(!tag.get("replace").getAsBoolean() && entries.contains("justpowers:malevolent_shrine")
                        && entries.contains("justpowers:barrage") && !entries.contains("minecraft:player_attack"),
                        "rapid hits use dedicated damage types");
                var damage=JsonParser.parseReader(domain).getAsJsonObject();
                check(lang.has("death.attack."+damage.get("message_id").getAsString())
                        && "never".equals(damage.get("scaling").getAsString()),"domain damage metadata");
            }
            icon(shrine.icon());
            localized(lang,shrine.displayName(),shrine.description(),shrine.energyName());
            int[] costs = {50,100,175,250,300,800};
            int[] seconds = {2,5,10,15,25,120};
            for (int i=0; i<6; i++) {
                var skill = skills.manual(i);
                check(skill.energyCost()==costs[i] && skill.cooldownTicks()==seconds[i]*20,"balance "+i);
                check(skills.findManual(skill.id()).orElseThrow()==skill,"lookup "+i);
                icon(skill.icon());
                localized(lang,skill.displayName(),skill.description());
            }
            for (var skill : skills.passives()) {
                icon(skill.icon());
                localized(lang,skill.displayName(),skill.description());
            }
        }
        DismantleChecks.run();
        DomainChecks.run();
        System.out.println("Just Powers passed " + assertions + " checks");
    }

    private static void localized(JsonObject lang, Component... values) {
        for (var value : values) {
            String key = ((TranslatableContents)value.getContents()).getKey();
            check(lang.has(key) && !lang.get(key).getAsString().isBlank(),key);
        }
    }

    private static void icon(ResourceLocation id) {
        check(PowerChecks.class.getResource("/assets/"+id.getNamespace()+"/"+id.getPath())!=null,id.toString());
    }

    static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
        assertions++;
    }

    private static void reject(Runnable action) {
        try { action.run(); }
        catch (IllegalArgumentException expected) { assertions++; return; }
        throw new AssertionError("Invalid definition accepted");
    }
}
