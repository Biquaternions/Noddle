package io.canvasmc.noodle.service;

import org.jspecify.annotations.NullMarked;
import org.springframework.core.io.Resource;

/**
 * @param content to be read once and closed by the caller
 */
@NullMarked
public record ProfileContent(long sizeBytes, Resource content) {
}
