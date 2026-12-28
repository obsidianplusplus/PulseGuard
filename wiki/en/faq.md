# Troubleshooting and removal
[简体中文](../zh-CN/faq.md) · [English](../en/faq.md)

7.1 adds [200 callable operations and selective activation](compute.md). The service starts disabled. Existing 7.0 functionality remains independent.

Record the Paper build, Java version, plugin version and last change. Preserve the first full stack trace. Repeated hot reloads can hide the original error.

## Why is the difference small?

A fresh install leaves simulation intact. It starts no generation task and freezes no entities. Core needs a separate startup option and can help only when matched code runs. Database, network or unrelated plugin bottlenecks may dominate. Follow the [comparison guide](compatibility.md).

## Startup fails or no sites are active

- Check Java, file names and the working directory. Put the agent option before `-jar`. Quote the entire option if the path contains spaces. Remove it if Core is missing.
- If `/pulse core` cannot detect the agent, check the actual JVM arguments and log. Some classes load only after a world or mechanism becomes active.
- A mismatch leaves the original class intact. Never replace hashes by hand. Check the matrix and duplicate agents. For `VerifyError`, `ClassFormatError`, `LinkageError` or unusual event behavior, remove the agent argument, restart and repeat the test.

## How do I isolate a Core change?

Keep `-javaagent:PulseGuard-Core-7.0.0.jar` and add `-Dpulseguard.core.disable=path,collision,mob` before `-jar`. Restart and check `/pulse core` for the path, collision and mob exclusions. Valid names are `ai`, `path`, `collision`, `hopper`, `wire`, `chunk`, `packet`, `mob`, `world`, `network` and `foundation`. Narrow the comparison to one group at a time with the same world, plugins and actions.

- A disabled group retains each matching class in full. Other site counts in that class can also decrease. Exclusion counts increase only as matching classes load. Generic changes in other classes can still apply with all eleven groups excluded.
- If the log shows `Unknown disabled group`, the invalid name left Core inactive for this launch. Fix the spelling or remove `-Dpulseguard.core.disable=…` and restart. Neither `/pulse reload` nor `observe` reloads the JVM agent. See [startup switches](config.md).

## Where did profiles go?

Edit only `settings.yml`. The legacy `/pulse profile` command prints migration help. `/pulse mode observe` is temporary and leaves the file alone. Console commands can omit the slash. Check `pulseguard.admin` for permissions. Keep administrative access and exact coordinates private.

## Why is generation waiting?

Check `/pulse pregen status` and `/pulse chunks` for warmup, bursts, player count, heap use, chunk pressure and manual pauses. Restored jobs require `/pulse pregen resume`. Border changes and failed loads may stop a job. Avoid editing progress counters to skip gaps.

## Why do target counts differ at the same radius?

`/pulse pregen start world 0 0 8` expands from the center to cover a square of 289 targets. `/pulse pregen circle world 0 0 8` selects the 197 targets inside the disk. `/pulse pregen ring world 0 0 8 4` skips the 49 covered inner targets as well, leaving 148. The last two arguments are the outer radius and the already covered inner radius in chunks, in that order. An inner radius of 0 excludes the center chunk.

`ring` skips the entire inner disk including its boundary. Use `circle` again if there might be holes. Paper may write neighboring chunks while generating dependencies. The `PG6D` checkpoint stores shape and contiguous progress. After restoring, check `/pulse pregen status`. See [pregeneration and recovery](chunks.md).

## Full removal

1. Stop pregeneration and export any needed reports. Run `/pulse mode observe` to attempt distance restoration and check `/pulse worlds` and `/pulse network`.
2. Visit every affected decoration chunk and run `/pulse decor thaw`. The tag may already be gone, but the entity and ownership record must exist.
3. Stop the server. Follow [Native tools](tools.md) to undo selected settings. Remove the Core `-javaagent` and `-Dpulseguard.core.disable=…` options before moving Core and the plugin out. Keep a backup of data and logs.
4. Restart and verify. Generated terrain, existing compressed chunks and previously cancelled events cannot be undone by uninstalling. Restore a world backup if needed.

## Reporting issues and privacy

Include reproduction steps, enabled switches, expected and actual results, Core status and results with it disabled. Redact player identities, coordinates, world names, addresses, tokens and sensitive configuration. Avoid sharing an entire server directory.
