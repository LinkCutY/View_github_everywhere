package everywhere;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import static java.lang.foreign.ValueLayout.*;

// The DPAPI DATA_BLOB structure on 64-bit Windows is a DWORD, padding, then a pointer.
final class WindowsVault {
    static String seal(String key) throws Exception {
        return Base64.getEncoder().encodeToString(transform(key.getBytes(StandardCharsets.UTF_8), true));
    }
    static String unseal(String value) throws Exception {
        return new String(transform(Base64.getDecoder().decode(value),false),StandardCharsets.UTF_8);
    }

    private static byte[] transform(byte[] source, boolean encrypt) throws Exception {
        try(Arena arena=Arena.ofConfined()){
            Linker linker=Linker.nativeLinker();
            String folder=System.getenv("SystemRoot")+"\\System32\\";
            SymbolLookup crypt=SymbolLookup.libraryLookup(folder+"Crypt32.dll",arena);
            SymbolLookup kernel=SymbolLookup.libraryLookup(folder+"Kernel32.dll",arena);
            MethodHandle call=linker.downcallHandle(crypt.find(encrypt?"CryptProtectData":"CryptUnprotectData").orElseThrow(),
                    FunctionDescriptor.of(JAVA_INT,ADDRESS,ADDRESS,ADDRESS,ADDRESS,ADDRESS,JAVA_INT,ADDRESS));
            MethodHandle free=linker.downcallHandle(kernel.find("LocalFree").orElseThrow(),FunctionDescriptor.of(ADDRESS,ADDRESS));
            MemorySegment input=arena.allocate(16,8),output=arena.allocate(16,8),nil=MemorySegment.NULL;
            input.set(JAVA_INT,0,source.length);
            input.set(ADDRESS,8,arena.allocateFrom(JAVA_BYTE,source));
            if((int)call.invokeExact(input,nil,nil,nil,nil,1,output)==0) throw new Exception("DPAPI failed");
            MemorySegment raw=output.get(ADDRESS,8).reinterpret(output.get(JAVA_INT,0));
            try { return raw.toArray(JAVA_BYTE); }
            finally { raw.fill((byte)0); MemorySegment unused=(MemorySegment)free.invokeExact(raw); }
        } catch(Throwable e){ throw new Exception("Windows key protection unavailable",e); }
    }
}
