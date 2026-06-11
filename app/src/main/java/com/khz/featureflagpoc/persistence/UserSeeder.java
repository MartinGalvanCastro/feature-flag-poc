package com.khz.featureflagpoc.persistence;

import com.khz.featureflagpoc.model.Plan;
import jakarta.annotation.PostConstruct;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
class UserSeeder {

    private final UserJpaRepository repo;

    @PostConstruct
    void seed() {
        if (repo.count() > 0) {
            return;
        }
        repo.saveAll(List.of(
                new UserEntity("alice", "Alice", Plan.FREE,       "ES"),
                new UserEntity("bob",   "Bob",   Plan.PRO,        "ES"),
                new UserEntity("carol", "Carol", Plan.ENTERPRISE, "US"),
                new UserEntity("dave",  "Dave",  Plan.FREE,       "US")
        ));
        log.info("Seeded {} users into H2", repo.count());
    }
}
