package com.khz.featureflagpoc.service;

import com.khz.featureflagpoc.flags.AppFlag;
import org.springframework.stereotype.Service;

// Pattern: static enum accessor (Togglz-style). No DI cost for the flag check.
// User context flows in implicitly through the request-scoped CurrentUserHolder.
@Service
public class GreetingService {

    public String greet(String user) {
        return AppFlag.FRIENDLY_GREETING.isActive()
                ? "Hey " + user + "!"
                : "Hello " + user;
    }
}
