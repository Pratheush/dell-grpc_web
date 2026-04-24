DROP TABLE IF EXISTS oauth_user;

CREATE TABLE oauth_user (
                            id BIGINT AUTO_INCREMENT PRIMARY KEY,
                            username VARCHAR(50) NOT NULL UNIQUE,
                            password VARCHAR(100) NOT NULL,
                            roles VARCHAR(50) NOT NULL
);
