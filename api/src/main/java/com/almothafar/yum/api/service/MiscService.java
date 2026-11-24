package com.almothafar.yum.api.service;

import org.springframework.stereotype.Service;

@Service
public interface MiscService {
    /**
     * Just for fun :)
     * <p>
     * A joke about religion is skipped and another one asked for, up to 3 tries; see {@link JokeProperties}.
     *
     * @return Random joke, or a fallback joke when Spoonacular's answer has no text or every try was about religion
     */
    String tellMeRandomJoke();

    /**
     * A food fact, which the login page shows first, since Spoonacular's jokes are for adults. Not filtered: it states facts.
     *
     * @return Random food trivia, or a fallback text when Spoonacular's answer has no text
     */
    String tellMeRandomTrivia();
}
