import com.dylibso.chicory.build.time.compiler.Config;
import com.dylibso.chicory.build.time.compiler.Generator;

import java.nio.file.Path;

/** Turns the WebAssembly of the rules into Java classes; rules.gradle runs it. */
public class Generate {
    public static void main(String[] args) throws Exception {
        Path out = Path.of(args[1]);
        Generator generator = new Generator(Config.builder()
                .withWasmFile(Path.of(args[0]))
                .withName("com.universium.astrafabrica.core.wasm.Rules")
                .withTargetClassFolder(out.resolve("classes"))
                .withTargetSourceFolder(out.resolve("java"))
                .withTargetWasmFolder(out.resolve("classes"))
                .build());
        generator.generateMetaWasm(generator.generateResources());
        generator.generateSources();
    }
}
