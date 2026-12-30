import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.ClassTransform;
import java.lang.classfile.CodeModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.NewObjectInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Makes Java keep its method types in a ShardedMap.
 * <pre>java PatchMethodTypes.java &lt;folder of java.base's classes&gt;</pre>
 */
public final class PatchMethodTypes {

    private static final ClassDesc SHARDED = ClassDesc.of("java.lang.invoke.ShardedMap");

    public static void main(String[] args) throws IOException {
        // The supplier MethodType gives its intern table
        final Path file = Path.of(args[0], "java/lang/invoke/MethodType$1.class");
        final ClassModel supplier = ClassFile.of().parse(file);
        if (supplier.methods().stream().filter(PatchMethodTypes::makesTheMap).count() != 1) {
            throw new IllegalStateException("MethodType$1 no longer makes the map of method types, see README.md");
        }
        Files.write(file, ClassFile.of().transformClass(supplier, ClassTransform.transformingMethods(
                PatchMethodTypes::makesTheMap,
                (method, element) -> {
                    if (element instanceof CodeModel) {
                        method.withCode(code -> code.new_(SHARDED).dup()
                                .invokespecial(SHARDED, ConstantDescs.INIT_NAME, ConstantDescs.MTD_void)
                                .areturn());
                    } else {
                        method.with(element);
                    }
                })));
    }

    private static boolean makesTheMap(MethodModel method) {
        return method.code().stream().flatMap(code -> code.elementStream())
                .anyMatch(element -> element instanceof NewObjectInstruction made
                        && made.className().asInternalName().equals("java/util/concurrent/ConcurrentHashMap"));
    }
}
