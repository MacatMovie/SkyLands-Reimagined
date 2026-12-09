package net.deepcanion.skylands.compat;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.IdentityHashMap;
import java.util.Comparator;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.*;

/** Stable description of the private bytecode layout used by the mapping hooks.
 * Ignores debug metadata, stack-map frames, constant-pool order and unrelated methods. */
public final class XaeroHookFingerprint {
    private XaeroHookFingerprint() { }
    private static void add(StringBuilder out, Object value) {
        String s = String.valueOf(value);
        out.append(s.length()).append(':').append(s).append(';');
    }
    public static String fingerprint(byte[] bytes, String methods, String fields) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        StringBuilder out = new StringBuilder();
        add(out, node.name); add(out, node.superName); add(out, node.access); add(out, node.interfaces);
        for (String field : fields.isEmpty() ? new String[0] : fields.split(",")) {
            var matches = node.fields.stream().filter(f -> f.name.equals(field)).toList();
            if (matches.size() != 1) throw new IllegalArgumentException("Missing or ambiguous field " + field);
            var f = matches.getFirst();
            add(out, f.name); add(out, f.desc); add(out, f.access); add(out, f.value);
        }
        for (String method : methods.split(",")) {
            var matches = node.methods.stream().filter(m -> m.name.equals(method)).toList();
            if (matches.isEmpty()) throw new IllegalArgumentException("Missing method " + method);
            for (MethodNode m : matches.stream().sorted(Comparator.comparing(x -> x.desc)).toList()) {
                add(out, m.name); add(out, m.desc); add(out, m.access); add(out, m.maxLocals); add(out, m.maxStack);
                // Identify labels by instruction offset, not object identity or debug label count.
                var labels = new IdentityHashMap<LabelNode, Integer>();
                int index = 0;
                for (var insn : m.instructions) {
                    if (insn instanceof LabelNode l) labels.put(l, index);
                    if (insn.getOpcode() >= 0) index++;
                }
                for (var insn : m.instructions) {
                    if (insn.getOpcode() < 0) continue;
                    add(out, insn.getOpcode());
                    switch (insn) {
                        case IntInsnNode i -> add(out, i.operand);
                        case VarInsnNode i -> add(out, i.var);
                        case TypeInsnNode i -> add(out, i.desc);
                        case FieldInsnNode i -> { add(out, i.owner); add(out, i.name); add(out, i.desc); }
                        case MethodInsnNode i -> { add(out, i.owner); add(out, i.name); add(out, i.desc); add(out, i.itf); }
                        case InvokeDynamicInsnNode i -> { add(out, i.name); add(out, i.desc); add(out, i.bsm); for (var arg : i.bsmArgs) add(out, arg); }
                        case JumpInsnNode i -> add(out, labels.get(i.label));
                        case LdcInsnNode i -> { add(out, i.cst.getClass().getSimpleName()); add(out, i.cst); }
                        case IincInsnNode i -> { add(out, i.var); add(out, i.incr); }
                        case TableSwitchInsnNode i -> { add(out, i.min); add(out, i.max); add(out, labels.get(i.dflt)); for (var l : i.labels) add(out, labels.get(l)); }
                        case LookupSwitchInsnNode i -> { add(out, i.keys); add(out, labels.get(i.dflt)); for (var l : i.labels) add(out, labels.get(l)); }
                        case MultiANewArrayInsnNode i -> { add(out, i.desc); add(out, i.dims); }
                        case InsnNode i -> { }
                        default -> throw new IllegalArgumentException("Unrecognized instruction " + insn.getType());
                    }
                }
                add(out, "handlers");
                if (m.tryCatchBlocks != null) for (var t : m.tryCatchBlocks) {
                    add(out, labels.get(t.start)); add(out, labels.get(t.end)); add(out, labels.get(t.handler)); add(out, t.type);
                }
            }
        }
        String canonical = out.toString();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
