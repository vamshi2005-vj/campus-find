CREATE DATABASE IF NOT EXISTS campus_find
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE campus_find;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  full_name VARCHAR(120) NOT NULL,
  email VARCHAR(150) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  roll_number VARCHAR(40) UNIQUE,
  role ENUM('STUDENT','STAFF','ADMIN') NOT NULL DEFAULT 'STUDENT',
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME(6),
  updated_at DATETIME(6),
  INDEX idx_users_role (role)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS found_items (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  item_code VARCHAR(20) NOT NULL UNIQUE,
  finder_id BIGINT NOT NULL,
  category ENUM('ELECTRONICS','WALLET','ID_CARD','CERTIFICATE','KEYS','BOTTLE','BAG','BOOKS','OTHER') NOT NULL,
  subtype VARCHAR(60) NOT NULL,
  brand VARCHAR(60) NOT NULL DEFAULT 'UNKNOWN',
  primary_color VARCHAR(40) NOT NULL DEFAULT 'UNKNOWN',
  public_summary TEXT,
  private_details TEXT,
  detected_roll_number VARCHAR(40),
  blurred_image_url VARCHAR(500),
  original_image_url VARCHAR(500) NOT NULL,
  custody_holder ENUM('FINDER','SECURITY_DESK','ADMIN_BLOCK') NOT NULL DEFAULT 'FINDER',
  status ENUM('PROCESSING','OPEN','PENDING_DROP_OFF','IN_STAFF_CUSTODY','CLAIM_APPROVED','RETURNED','ARCHIVED') NOT NULL DEFAULT 'PROCESSING',
  found_location VARCHAR(150) NOT NULL,
  found_at DATETIME(6) NOT NULL,
  drop_off_deadline DATETIME(6),
  created_at DATETIME(6),
  updated_at DATETIME(6),
  CONSTRAINT fk_found_finder FOREIGN KEY (finder_id) REFERENCES users(id),
  INDEX idx_found_matching (status, category, found_at),
  INDEX idx_found_tags (category, subtype, brand, primary_color),
  INDEX idx_found_roll (detected_roll_number),
  INDEX idx_found_custody (custody_holder, status)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS lost_items (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  owner_id BIGINT NOT NULL,
  category ENUM('ELECTRONICS','WALLET','ID_CARD','CERTIFICATE','KEYS','BOTTLE','BAG','BOOKS','OTHER') NOT NULL,
  subtype VARCHAR(60) NOT NULL,
  brand VARCHAR(60) NOT NULL DEFAULT 'UNKNOWN',
  primary_color VARCHAR(40) NOT NULL DEFAULT 'UNKNOWN',
  description TEXT NOT NULL,
  clean_summary TEXT,
  image_url VARCHAR(500),
  status ENUM('PROCESSING','OPEN','RESOLVED','CLOSED') NOT NULL DEFAULT 'PROCESSING',
  lost_location VARCHAR(150) NOT NULL,
  lost_at DATETIME(6) NOT NULL,
  created_at DATETIME(6),
  updated_at DATETIME(6),
  CONSTRAINT fk_lost_owner FOREIGN KEY (owner_id) REFERENCES users(id),
  INDEX idx_lost_matching (status, category, lost_at),
  INDEX idx_lost_owner (owner_id, status)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS claims (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  found_item_id BIGINT NOT NULL,
  claimant_id BIGINT NOT NULL,
  verification_questions_json JSON,
  claimant_answers_json JSON,
  ai_decision ENUM('PENDING','APPROVED','NEEDS_HUMAN_REVIEW','REJECTED') NOT NULL DEFAULT 'PENDING',
  ai_reasoning VARCHAR(500),
  failed_attempts INT NOT NULL DEFAULT 0,
  handover_otp_hash VARCHAR(255),
  otp_expires_at DATETIME(6),
  status ENUM('PENDING_VERIFICATION','APPROVED','REJECTED','COMPLETED','EXPIRED') NOT NULL DEFAULT 'PENDING_VERIFICATION',
  reviewed_by_user_id BIGINT,
  created_at DATETIME(6),
  updated_at DATETIME(6),
  CONSTRAINT fk_claim_item FOREIGN KEY (found_item_id) REFERENCES found_items(id),
  CONSTRAINT fk_claim_claimant FOREIGN KEY (claimant_id) REFERENCES users(id),
  CONSTRAINT fk_claim_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES users(id),
  UNIQUE KEY uk_claim_per_item_user (found_item_id, claimant_id),
  INDEX idx_claims_item_status (found_item_id, status),
  INDEX idx_claims_claimant (claimant_id, status)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS custody_logs (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  found_item_id BIGINT NOT NULL,
  from_holder ENUM('NONE','FINDER','SECURITY_DESK','ADMIN_BLOCK','OWNER') NOT NULL,
  to_holder ENUM('FINDER','SECURITY_DESK','ADMIN_BLOCK','OWNER') NOT NULL,
  action_type ENUM('REPORTED','DROP_OFF_REQUESTED','RECEIVED_AT_DESK','REVERTED_TO_FINDER','HANDED_OVER') NOT NULL,
  handled_by_user_id BIGINT NOT NULL,
  notes VARCHAR(255),
  changed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  CONSTRAINT fk_custody_item FOREIGN KEY (found_item_id) REFERENCES found_items(id),
  CONSTRAINT fk_custody_handler FOREIGN KEY (handled_by_user_id) REFERENCES users(id),
  INDEX idx_custody_item_time (found_item_id, changed_at)
) ENGINE=InnoDB;

ALTER TABLE found_items
  MODIFY category ENUM('ELECTRONICS','WALLET','ID_CARD','CERTIFICATE','KEYS','BOTTLE','BAG','BOOKS','OTHER') NOT NULL;

ALTER TABLE lost_items
  MODIFY category ENUM('ELECTRONICS','WALLET','ID_CARD','CERTIFICATE','KEYS','BOTTLE','BAG','BOOKS','OTHER') NOT NULL;
