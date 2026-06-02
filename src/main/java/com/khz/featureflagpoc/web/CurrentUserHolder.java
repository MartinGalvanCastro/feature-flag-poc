package com.khz.featureflagpoc.web;

import com.khz.featureflagpoc.model.User;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.RequestScope;

@Component
@RequestScope
public class CurrentUserHolder {

    private User user;

    public void set(User user) {
        this.user = user;
    }

    public User get() {
        return user;
    }
}
