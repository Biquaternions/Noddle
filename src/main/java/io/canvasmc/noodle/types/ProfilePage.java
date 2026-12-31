package io.canvasmc.noodle.types;

import io.canvasmc.noodle.database.entity.ProfileEntity;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * @param nextCursor null on the last page
 */
@NullMarked
public record ProfilePage(List<ProfileEntity> profiles, @Nullable String nextCursor) {
}
