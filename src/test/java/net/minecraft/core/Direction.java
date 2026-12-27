package net.minecraft.core;
import java.util.*;

public enum Direction {
    NORTH, WEST, EAST, SOUTH;
    public enum Plane implements Iterable<Direction> {
        HORIZONTAL;
        public static int calls;
        @Override public Iterator<Direction> iterator(){
            calls++;
            return List.of(WEST,EAST,SOUTH,NORTH).iterator();
        }
    }
}
