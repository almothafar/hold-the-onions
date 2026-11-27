package com.almothafar.yum.api.service;

public interface MiscService {
    /**
     * Just for fun :)
     * <p>
     * A joke about religion is skipped and another one asked for, up to 3 tries; see {@link JokeProperties}. Every try counts against the jokes'
     * {@link FetchLimit}, unless Spoonacular answers it with an error it charges nothing for. No joke is asked for while Spoonacular's quota for the day
     * is below the {@link QuotaReserve}.
     * <p>
     * When there is no new joke, because Spoonacular's answer has no text, every try was about religion, the quota left is below the reserve, or the
     * limit is reached, it answers a joke from the {@link TextPool}, and a fallback joke while the pool is empty, which it always is when switched off.
     *
     * @return Random joke, from Spoonacular or the pool, or a fallback joke
     */
    String tellMeRandomJoke();

    /**
     * A food fact, which the login page shows first, since Spoonacular's jokes are for adults. Not filtered: it states facts.
     * <p>
     * When there is no new trivia, because Spoonacular's answer has no text, the quota left is below the {@link QuotaReserve}, or the trivia's
     * {@link FetchLimit} is reached, it answers trivia from the {@link TextPool}, and a fallback text while the pool is empty, which it always is
     * when switched off.
     *
     * @return Random food trivia, from Spoonacular or the pool, or a fallback text
     */
    String tellMeRandomTrivia();
}
