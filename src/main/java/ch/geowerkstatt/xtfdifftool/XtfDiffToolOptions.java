package ch.geowerkstatt.xtfdifftool;

import ch.geowerkstatt.xtfdifftool.value.LocationKind;

import java.util.Optional;
import java.util.Set;

public record XtfDiffToolOptions(
        String firstXtfFile,
        String secondXtfFile,
        String diffOutputFile,
        Optional<String> logfile,
        Optional<String> modelDir,
        Optional<String> proxyHost,
        Optional<String> proxyPort,
        boolean verbose,
        Set<LocationKind> locationKinds
) {
}
