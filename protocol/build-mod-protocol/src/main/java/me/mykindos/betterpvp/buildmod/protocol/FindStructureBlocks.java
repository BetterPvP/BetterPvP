package me.mykindos.betterpvp.buildmod.protocol;

import lombok.Value;

/** Asks for the blocks of a structure that game servers have, by its name. {@link StructureBlocks} answers, or nothing does. */
@Value
public class FindStructureBlocks {

    String structure;
}
