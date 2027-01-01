package starflow;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

public class Assets {
    public static void main(String[] args)throws Exception{
        ByteArrayOutputStream png=new ByteArrayOutputStream();
        ImageIO.write(StarFlow.logo(),"png",png);
        Files.write(Paths.get("build/res/drawable-nodpi/starflow.png"),png.toByteArray());
        ByteBuffer ico=ByteBuffer.allocate(22+png.size()).order(ByteOrder.LITTLE_ENDIAN);
        ico.putShort((short)0).putShort((short)1).putShort((short)1).putInt(0)
                .putShort((short)1).putShort((short)32).putInt(png.size()).putInt(22).put(png.toByteArray());
        Files.write(Paths.get("build/StarFlow.ico"),ico.array());
    }
}
