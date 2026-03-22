package nl.sol.vampiredatabase.common.versioning;

import org.jooq.Field;
import org.jooq.Table;

public record VersionedInsertSpec(Table<?> table, Field<?>[] columns, Object[] values) {}
