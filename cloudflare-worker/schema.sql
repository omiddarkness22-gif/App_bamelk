-- Bamelk Real Estate Database Schema for Cloudflare D1 (SQLite)
-- Matches the existing Web Application tables & column names exactly.
-- Safe to run on an existing D1 database (CREATE TABLE IF NOT EXISTS does not overwrite data).

-- 1. Table: users
CREATE TABLE IF NOT EXISTS users (
    id TEXT PRIMARY KEY,
    name TEXT NOT NULL UNIQUE,
    displayName TEXT DEFAULT NULL,
    email TEXT DEFAULT NULL,
    role TEXT NOT NULL DEFAULT 'CONSULTANT',
    password TEXT NOT NULL,
    emailNotificationsEnabled INTEGER DEFAULT 0,
    permissions TEXT DEFAULT NULL,
    dismissedMatches TEXT DEFAULT NULL,
    createdAt TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_users_name ON users(name);

-- 2. Table: properties
CREATE TABLE IF NOT EXISTS properties (
    id TEXT PRIMARY KEY,
    title TEXT NOT NULL,
    type TEXT NOT NULL,
    transactionType TEXT NOT NULL,
    price REAL NOT NULL DEFAULT 0,
    deposit REAL DEFAULT NULL,
    rent REAL DEFAULT NULL,
    description TEXT DEFAULT NULL,
    location_lat REAL NOT NULL DEFAULT 0,
    location_lng REAL NOT NULL DEFAULT 0,
    ownerId TEXT NOT NULL,
    status TEXT NOT NULL DEFAULT 'AVAILABLE',
    images TEXT DEFAULT NULL,
    area REAL DEFAULT NULL,
    yearBuilt INTEGER DEFAULT NULL,
    address TEXT DEFAULT NULL,
    isPrivate INTEGER DEFAULT 0,
    propertyOwnerName TEXT DEFAULT NULL,
    propertyOwnerPhone TEXT DEFAULT NULL,
    occupancyStatus TEXT DEFAULT NULL,
    documentType TEXT DEFAULT NULL,
    heatingSystem TEXT DEFAULT NULL,
    floorMaterial TEXT DEFAULT NULL,
    facadeType TEXT DEFAULT NULL,
    rooms INTEGER DEFAULT NULL,
    floor INTEGER DEFAULT NULL,
    unitPosition TEXT DEFAULT NULL,
    elevator INTEGER DEFAULT 0,
    parking INTEGER DEFAULT 0,
    storage INTEGER DEFAULT 0,
    createdAt TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_properties_owner ON properties(ownerId);
CREATE INDEX IF NOT EXISTS idx_properties_created ON properties(createdAt DESC);

-- 3. Table: buyers
CREATE TABLE IF NOT EXISTS buyers (
    id TEXT PRIMARY KEY,
    name TEXT DEFAULT NULL,
    phone TEXT DEFAULT NULL,
    transactionType TEXT NOT NULL,
    budget REAL NOT NULL DEFAULT 0,
    maxDeposit REAL DEFAULT NULL,
    maxRent REAL DEFAULT NULL,
    preferredType TEXT DEFAULT NULL,
    notes TEXT DEFAULT NULL,
    ownerId TEXT NOT NULL,
    isPrivate INTEGER DEFAULT 0,
    createdAt TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_buyers_owner ON buyers(ownerId);
CREATE INDEX IF NOT EXISTS idx_buyers_created ON buyers(createdAt DESC);

-- 4. Table: appointments
CREATE TABLE IF NOT EXISTS appointments (
    id TEXT PRIMARY KEY,
    matchId TEXT NOT NULL,
    buyerName TEXT NOT NULL,
    propertyTitle TEXT NOT NULL,
    date TEXT NOT NULL,
    time TEXT NOT NULL,
    notes TEXT DEFAULT NULL,
    ownerId TEXT NOT NULL,
    createdAt TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_appointments_owner ON appointments(ownerId);

-- 5. Table: messages
CREATE TABLE IF NOT EXISTS messages (
    id TEXT PRIMARY KEY,
    senderId TEXT NOT NULL,
    receiverId TEXT NOT NULL,
    text TEXT NOT NULL,
    readStatus INTEGER DEFAULT 0,
    createdAt TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_messages_sender ON messages(senderId, createdAt);
CREATE INDEX IF NOT EXISTS idx_messages_receiver ON messages(receiverId, createdAt);

-- 6. Table: notifications
CREATE TABLE IF NOT EXISTS notifications (
    id TEXT PRIMARY KEY,
    userId TEXT NOT NULL,
    text TEXT NOT NULL,
    readStatus INTEGER DEFAULT 0,
    createdAt TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notifications_user ON notifications(userId, createdAt DESC);

-- 7. Auxiliary Android-only tables (non-destructive, does not alter existing web tables)
CREATE TABLE IF NOT EXISTS buyer_notes (
    id TEXT PRIMARY KEY,
    buyerId TEXT NOT NULL,
    userId TEXT NOT NULL,
    text TEXT NOT NULL,
    stage TEXT DEFAULT NULL,
    createdAt TEXT DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_buyer_notes_user ON buyer_notes(userId, createdAt DESC);

CREATE TABLE IF NOT EXISTS buyer_meta (
    buyerId TEXT PRIMARY KEY,
    divarMonitored INTEGER NOT NULL DEFAULT 0
);
