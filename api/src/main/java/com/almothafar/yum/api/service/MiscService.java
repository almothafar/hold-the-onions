package com.almothafar.yum.api.service;

import org.springframework.stereotype.Service;

@Service
public interface MiscService {
    /**
     * Just for fun :)
     *
     * @return Random joke
     */
    String tellMeRandomJoke();
}
