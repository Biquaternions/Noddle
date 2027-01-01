package io.canvasmc.noodle.types;

import io.canvasmc.noodle.database.entity.UserEntity;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * @param nextCursor null on the last page
 */
@NullMarked
public record UserPage(List<UserEntity> users, @Nullable Long nextCursor) {
}
