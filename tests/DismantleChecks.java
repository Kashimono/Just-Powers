import com.google.gson.JsonParser;
import com.mojang.blaze3d.audio.OggAudioStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import net.aaron.justpowers.config.ShrineConfig;
import net.aaron.justpowers.power.shrine.DismantleCut;
import net.aaron.justpowers.power.shrine.DismantleCut.Angle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

final class DismantleChecks {
    static void run() throws Exception {
        PowerChecks.check(ShrineConfig.ARC_HALF_WIDTH.get()==3 && ShrineConfig.ARC_DEPTH.get()==5
                && ShrineConfig.ARC_BREAK.get(),"Dismantle defaults");
        BlockPos center=new BlockPos(-18,65,85);
        for (Direction face:Direction.values()) {
            Set<BlockPos> orientations=new HashSet<>();
            for (Angle angle:Angle.values()) {
                var cut=DismantleCut.onFace(center,face,Direction.NORTH,angle,3,5);
                orientations.add(cut.step());
                PowerChecks.check(cut.axis().dot(Vec3.atLowerCornerOf(face.getNormal()))==0
                        && Math.abs(cut.axis().length()-1)<1e-6,"tangent on "+face+" "+angle);
                Set<BlockPos> blocks=new HashSet<>();
                cut.carve(blocks::add);
                PowerChecks.check(blocks.size()==23 && blocks.contains(center)
                        && blocks.contains(center.relative(face.getOpposite(),4))
                        && blocks.contains(center.offset(cut.step().multiply(-3)))
                        && blocks.contains(center.offset(cut.step().multiply(3))),"7-wide tapered cut "+face+" "+angle);
            }
            PowerChecks.check(orientations.size()==4,"all four orientations on "+face);
        }
        var cut=DismantleCut.onFace(center,Direction.NORTH,Direction.SOUTH,Angle.HORIZONTAL,3,5);
        Set<BlockPos> attempts=new HashSet<>();
        PowerChecks.check(!cut.carve(pos->{attempts.add(pos); return false;}) && attempts.equals(Set.of(center)),
                "protected target blocks the whole cut");
        attempts.clear();
        BlockPos protectedBlock=center.south(2);
        BlockPos gap=center.offset(cut.step());
        cut.carve(pos -> {
            attempts.add(pos);
            return !pos.equals(protectedBlock) && !pos.equals(gap);
        });
        PowerChecks.check(!attempts.contains(center.south(3)) && !attempts.contains(gap.offset(cut.step()))
                && attempts.contains(center.subtract(cut.step())),"no tunneling through protected blocks or gaps");
        sounds();
    }

    private static void sounds() throws Exception {
        String root="/assets/justpowers/";
        try (var reader=new InputStreamReader(DismantleChecks.class.getResourceAsStream(root+"sounds.json"),
                StandardCharsets.UTF_8);
             var lang=new InputStreamReader(DismantleChecks.class.getResourceAsStream(root+"lang/en_us.json"),
                     StandardCharsets.UTF_8)) {
            var sounds=JsonParser.parseReader(reader).getAsJsonObject();
            var text=JsonParser.parseReader(lang).getAsJsonObject();
            for (String name:new String[]{"dismantle","destroyed_block"}) {
                var event=sounds.getAsJsonObject(name);
                var file=event.getAsJsonArray("sounds").get(0).getAsJsonObject();
                PowerChecks.check(file.get("name").getAsString().equals("justpowers:"+name)
                        && text.has(event.get("subtitle").getAsString()),"sound event and subtitle "+name);
                try (var stream=new OggAudioStream(DismantleChecks.class.getResourceAsStream(root+"sounds/"+name+".ogg"))) {
                    var decoded=stream.readAll();
                    PowerChecks.check(stream.getFormat().getChannels()==1 && stream.getFormat().getSampleRate()==44100
                            && decoded.remaining()>44100*4,"positional sound "+name);
                }
            }
        }
    }
}
