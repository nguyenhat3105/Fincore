package com.nguyencongnhat.fincore.identity.infrastructure.persistence;

import com.nguyencongnhat.fincore.identity.application.port.out.UserRepository;
import com.nguyencongnhat.fincore.identity.domain.Email;
import com.nguyencongnhat.fincore.identity.domain.User;
import com.nguyencongnhat.fincore.identity.domain.UserId;
import java.util.HashSet;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
class JpaUserRepositoryAdapter implements UserRepository {
    private final SpringDataUserRepository repository;

    JpaUserRepositoryAdapter(SpringDataUserRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean existsByEmail(Email email) {
        return repository.existsByEmail(email.value());
    }

    @Override
    public User save(User user) {
        return toDomain(repository.save(toEntity(user)));
    }

    @Override
    public Optional<User> findByEmail(Email email) {
        return repository.findByEmail(email.value()).map(JpaUserRepositoryAdapter::toDomain);
    }

    @Override
    public Optional<User> findById(UserId id) {
        return repository.findById(id.value()).map(JpaUserRepositoryAdapter::toDomain);
    }

    private static UserEntity toEntity(User user) {
        UserEntity entity = new UserEntity();
        entity.id = user.id().value();
        entity.email = user.email().value();
        entity.passwordHash = user.passwordHash();
        entity.status = user.status();
        entity.roles = new HashSet<>(user.roles());
        entity.version = user.version();
        entity.createdAt = user.createdAt();
        entity.updatedAt = user.updatedAt();
        return entity;
    }

    private static User toDomain(UserEntity entity) {
        return new User(
                new UserId(entity.id),
                new Email(entity.email),
                entity.passwordHash,
                entity.status,
                entity.roles,
                entity.version,
                entity.createdAt,
                entity.updatedAt);
    }
}
