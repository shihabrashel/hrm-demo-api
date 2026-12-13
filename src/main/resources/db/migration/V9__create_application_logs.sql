CREATE TABLE application_logs (
                                  id BIGINT NOT NULL AUTO_INCREMENT,
                                  logged_at DATETIME(6) NOT NULL,
                                  level VARCHAR(10) NOT NULL,
                                  event_code VARCHAR(60) NOT NULL,
                                  message VARCHAR(500) NOT NULL,
                                  user_id BIGINT NULL,

                                  CONSTRAINT pk_application_logs PRIMARY KEY (id),
                                  INDEX ix_application_logs_event_time (event_code, logged_at)
) ENGINE=InnoDB;