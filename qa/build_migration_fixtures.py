"""Build anonymized Room migration fixtures from a clean v1.7.6 emulator .backup."""
from pathlib import Path
import sqlite3
import sys

out = Path(__file__).resolve().parents[1] / "app/src/androidTest/assets"
out.mkdir(parents=True, exist_ok=True)
source = sqlite3.connect(Path(sys.argv[1]).resolve().as_uri() + "?mode=ro", uri=True)
assert source.execute("PRAGMA user_version").fetchone() == (2,)
for version in (1, 2):
    dest = out / f"room-v{version}.db"
    # Always create a fresh schema-only copy; never ship data from the input.
    with sqlite3.connect(":memory:") as db:
        for (sql,) in source.execute("SELECT sql FROM sqlite_master WHERE sql IS NOT NULL AND name NOT LIKE 'sqlite_%' ORDER BY type DESC"):
            db.execute(sql)
        if version == 1:
            db.execute("DROP TABLE user_payments")
        db.execute("INSERT INTO users VALUES ('T01','Prueba','M1',1,0,'[]','fixture')")
        db.execute("INSERT INTO receipts VALUES ('2025-01','2025-01-20','DEMO',10,18,1,1,2,1,1,0,'fixture')")
        db.execute("INSERT INTO readings VALUES ('r1','2025-01','T01',0,'2025-01-20',12,22,'fixture')")
        db.execute("INSERT INTO service_expenses VALUES ('s1','2025-01','Internet',10,1,1,1,'[\"T01\"]','fixture')")
        if version == 2:
            db.execute("INSERT INTO user_payments VALUES ('p1','2025-01','T01','PARTIAL',5,'2025-01-21','fixture')")
        if version == 2:
            for row in source.execute("SELECT id, identity_hash FROM room_master_table"):
                db.execute("INSERT INTO room_master_table VALUES (?,?)", row)
        db.execute(f"PRAGMA user_version={version}")
        db.commit()
        with sqlite3.connect(dest) as disk:
            db.backup(disk)
source.close()
