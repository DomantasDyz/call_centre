package lt.callcentre.repository;

import lt.callcentre.model.User;

public interface UserRepository {
    User findByUsername(String username);
}
