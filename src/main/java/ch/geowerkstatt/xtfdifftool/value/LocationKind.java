package ch.geowerkstatt.xtfdifftool.value;

/**
 * The kinds of location a change can get in the old and the new state.
 */
public enum LocationKind {
    /** For a map: WKT in 2D, arcs approximated, rounded to mm. */
    APPROXIMATED,

    /** Exact: ISO WKB in 2D as hex, arcs kept as arcs, not rounded. */
    EXACT
}
