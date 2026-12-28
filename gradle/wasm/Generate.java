import com.dylibso.chicory.build.time.compiler.Config;
import com.dylibso.chicory.build.time.compiler.Generator;

import java.nio.file.Path;

/** Turns a module's WebAssembly into Java classes; wasm-core.gradle runs it with: wasm file, output folder, class. */
public class Generate {
    public static void main(String[] args) throws Exception {
        Path out = Path.of(args[1]);
        Generator generator = new Generator(Config.builder()
                .withWasmFile(Path.of(args[0]))
                .withName(args[2])
                .withTargetClassFolder(out.resolve("classes"))
                .withTargetSourceFolder(out.resolve("java"))
                .withTargetWasmFolder(out.resolve("classes"))
                .build());
        generator.generateMetaWasm(generator.generateResources());
        generator.generateSources();
    }
}
