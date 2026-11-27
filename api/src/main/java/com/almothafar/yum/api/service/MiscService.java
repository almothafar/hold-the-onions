package com.almothafar.yum.api.service;

public interface MiscService {
    /**
     * Just for fun :)
     * <p>
     * A joke about religion is skipped and another one asked for, up to 3 tries; see {@link JokeProperties}. Every try counts against the jokes'
     * {@link FetchLimit}, unless Spoonacular answers it with an error it charges nothing for.
     *
     * @return Random joke, or a fallback joke when Spoonacular's answer has no text, every try was about religion or the limit is reached
     */
    String tellMeRandomJoke();

    /**
     * A food fact, which the login page shows first, since Spoonacular's jokes are for adults. Not filtered: it states facts.
     *
     * @return Random food trivia, or a fallback text when Spoonacular's answer has no text or the trivia's {@link FetchLimit} is reached
     */
    String tellMeRandomTrivia();
}
