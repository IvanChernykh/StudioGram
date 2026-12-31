import { createHash, randomBytes } from "node:crypto";
import { DatabaseSync } from "node:sqlite";

const digest = value => createHash("sha256").update(value).digest("hex");
const random = () => randomBytes(18).toString("base64url");
const inviteLifetime = 24 * 60 * 60 * 1000;

export function openStore(filename) {
  const db = new DatabaseSync(filename);
  db.exec(`
    PRAGMA journal_mode = WAL;
    CREATE TABLE IF NOT EXISTS bots (id INTEGER PRIMARY KEY, owner INTEGER NOT NULL, username TEXT NOT NULL);
    CREATE TABLE IF NOT EXISTS invites (hash TEXT PRIMARY KEY, owner INTEGER NOT NULL, expires INTEGER NOT NULL, accepted INTEGER);
    CREATE TABLE IF NOT EXISTS members (owner INTEGER NOT NULL, member INTEGER NOT NULL, PRIMARY KEY(owner, member));
    CREATE TABLE IF NOT EXISTS invoices (payload TEXT PRIMARY KEY, buyer INTEGER NOT NULL, stars INTEGER NOT NULL, expires INTEGER NOT NULL, approved INTEGER NOT NULL DEFAULT 0);
    CREATE TABLE IF NOT EXISTS payments (charge TEXT PRIMARY KEY, payload TEXT NOT NULL, buyer INTEGER NOT NULL, access_until INTEGER NOT NULL);
    CREATE TABLE IF NOT EXISTS payment_help (id INTEGER PRIMARY KEY, buyer INTEGER NOT NULL, body TEXT NOT NULL, created INTEGER NOT NULL);
    CREATE TABLE IF NOT EXISTS checkpoints (name TEXT PRIMARY KEY, value INTEGER NOT NULL);
  `);
  const exec = (sql, ...args) => db.prepare(sql).run(...args);
  const one = (sql, ...args) => db.prepare(sql).get(...args);
  return {
    close: () => db.close(),
    offset: () => one("SELECT value FROM checkpoints WHERE name = 'updates'")?.value ?? 0,
    checkpoint: value => exec("INSERT INTO checkpoints VALUES ('updates', ?) ON CONFLICT(name) DO UPDATE SET value = max(value, excluded.value)", value),
    addBot: (id, owner, username) => exec("INSERT INTO bots VALUES (?, ?, ?) ON CONFLICT(id) DO UPDATE SET owner = excluded.owner, username = excluded.username", id, owner, username),
    bots: owner => db.prepare("SELECT username FROM bots WHERE owner = ? ORDER BY username LIMIT 30").all(owner).map(row => row.username),
    members: owner => one("SELECT count(*) AS total FROM members WHERE owner = ?", owner).total,
    capacity: (owner, now) => one("SELECT coalesce(max(access_until), 0) AS expiry FROM payments WHERE buyer = ?", owner).expiry > now ? 25 : 5,
    issue(buyer, body, now) {
      if (one("SELECT count(*) AS total FROM payment_help WHERE buyer = ? AND created > ?", buyer, now - inviteLifetime).total >= 3) return null;
      return exec("INSERT INTO payment_help(buyer, body, created) VALUES (?, ?, ?)", buyer, body, now).lastInsertRowid;
    },
    invite(owner, now) {
      if (this.members(owner) >= this.capacity(owner, now)) return null;
      exec("DELETE FROM invites WHERE expires <= ?", now);
      if (one("SELECT count(*) AS total FROM invites WHERE owner = ? AND accepted IS NULL", owner).total >= 10) return null;
      const code = random();
      exec("INSERT INTO invites VALUES (?, ?, ?, NULL)", digest(code), owner, now + inviteLifetime);
      return code;
    },
    accept(code, member, now) {
      db.exec("BEGIN IMMEDIATE");
      try {
        const row = one("SELECT owner FROM invites WHERE hash = ? AND owner <> ? AND expires > ? AND accepted IS NULL",
          digest(code), member, now);
        let accepted = false;
        if (row && this.members(row.owner) < this.capacity(row.owner, now)) {
          accepted = Boolean(exec("UPDATE invites SET accepted = ? WHERE hash = ? AND accepted IS NULL", member, digest(code)).changes);
          if (accepted) exec("INSERT OR IGNORE INTO members VALUES (?, ?)", row.owner, member);
        }
        db.exec("COMMIT");
        return accepted;
      } catch (error) {
        db.exec("ROLLBACK");
        throw error;
      }
    },
    newInvoice(buyer, stars, now) {
      exec("DELETE FROM invoices WHERE expires <= ? AND approved = 0", now);
      const pending = one("SELECT payload, approved FROM invoices WHERE buyer = ? AND stars = ? AND expires > ?", buyer, stars, now);
      if (pending) return pending.approved ? null : pending.payload;
      const payload = "studio_" + random();
      exec("INSERT INTO invoices(payload, buyer, stars, expires) VALUES (?, ?, ?, ?)", payload, buyer, stars, now + 30 * 60 * 1000);
      return payload;
    },
    checkout(payload, buyer, stars, now) {
      return Boolean(exec("UPDATE invoices SET approved = 1 WHERE payload = ? AND buyer = ? AND stars = ? AND expires > ? AND approved = 0", payload, buyer, stars, now).changes);
    },
    payment(payload, buyer, stars, charge, expires, now, recurring = false) {
      if (!Number.isSafeInteger(expires) || expires * 1000 <= now || expires * 1000 > now + 32 * inviteLifetime) return false;
      if (!one("SELECT 1 FROM invoices WHERE payload = ? AND buyer = ? AND stars = ? AND approved = 1", payload, buyer, stars)) return false;
      if (recurring && !one("SELECT 1 FROM payments WHERE buyer = ? AND payload = ?", buyer, payload)) return false;
      return Boolean(exec("INSERT OR IGNORE INTO payments VALUES (?, ?, ?, ?)", charge, payload, buyer, expires * 1000).changes);
    },
    expires: buyer => one("SELECT coalesce(max(access_until), 0) AS expiry FROM payments WHERE buyer = ?", buyer).expiry,
  };
}
