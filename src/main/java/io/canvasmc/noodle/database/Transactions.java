package io.canvasmc.noodle.database;

import org.jooq.DSLContext;
import org.jooq.TransactionalPublishable;
import org.jspecify.annotations.NullMarked;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * The only way a jOOQ reactive transaction may be turned into a {@link Mono}.
 *
 * <p>jOOQ forwards the transactional publisher's value as soon as it is produced and commits only when that publisher
 * completes. {@code Mono.from(dsl.transactionPublisher(...))} completes on the first value and cancels the rest, so the
 * caller would carry on before the commit. Here the value is held back until the commit succeeded.</p>
 */
@NullMarked
public final class Transactions {

    private Transactions() {
    }

    /**
     * @param work must emit at most one value
     * @return the value, emitted after the commit; an error (and a rolled back transaction) if {@code work} fails
     */
    public static <T> Mono<T> run(final DSLContext dsl, final TransactionalPublishable<T> work) {
        return Flux.from(dsl.transactionPublisher(work)).singleOrEmpty();
    }

}
