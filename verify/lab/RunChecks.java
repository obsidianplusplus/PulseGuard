package io.pulseguard.lab;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.*;
import java.util.jar.JarFile;

/** Use only the matching, trusted PulseGuard artifact. Never downloads code. */
public final class RunChecks {
    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !RunChecks.class.desiredAssertionStatus())
            throw new IllegalArgumentException("java -ea -jar PulseGuard-Checks-7.1.0.jar plugins/PulseGuard-7.1.0.jar M001,W001");
        Path plugin = Path.of(args[0]).toRealPath();
        try (var jar = new JarFile(plugin.toFile())) {
            if (jar.getEntry("io/pulseguard/PulseGuard.class")==null
                || jar.getEntry("io/pulseguard/lab/ComputeEngine.class")==null)
                throw new IllegalArgumentException("Select the main plugin, not Core");
        }
        URL checks = RunChecks.class.getProtectionDomain().getCodeSource().getLocation();
        try (var loader = new URLClassLoader(new URL[]{checks,plugin.toUri().toURL()}, ClassLoader.getPlatformClassLoader())) {
            loader.setDefaultAssertionStatus(true);
            var check = Class.forName("io.pulseguard.lab.ContractCheck",true,loader);
            check.getMethod("main",String[].class).invoke(null,(Object)new String[]{plugin.toString(),args[1]});
        }
    }
}
