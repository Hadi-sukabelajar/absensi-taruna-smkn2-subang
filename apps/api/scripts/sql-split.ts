// Pecah berkas SQL migrasi menjadi pernyataan-pernyataan untuk driver
// Neon HTTP (satu query per permintaan). Menangani komentar --, string
// kutip tunggal, dan blok dollar-quoting ($$ ... $$) seperti DO $$ ... $$.
// BEGIN/COMMIT dibuang: tiap pernyataan berjalan sendiri-sendiri, dan
// migrasi ditulis idempoten sehingga aman diulang bila berhenti di tengah.

export function splitSqlStatements(sql: string): string[] {
  const statements: string[] = [];
  let current = "";
  let i = 0;

  const push = () => {
    const statement = current.trim();
    current = "";
    if (!statement) return;
    if (/^(BEGIN|COMMIT|ROLLBACK)$/i.test(statement)) return;
    statements.push(statement);
  };

  while (i < sql.length) {
    const ch = sql[i] as string;
    const next = sql[i + 1] ?? "";

    // Komentar baris --
    if (ch === "-" && next === "-") {
      while (i < sql.length && sql[i] !== "\n") i += 1;
      current += "\n";
      continue;
    }
    // String kutip tunggal ('' adalah escape)
    if (ch === "'") {
      current += ch;
      i += 1;
      while (i < sql.length) {
        current += sql[i];
        if (sql[i] === "'") {
          if (sql[i + 1] === "'") {
            current += "'";
            i += 2;
            continue;
          }
          i += 1;
          break;
        }
        i += 1;
      }
      continue;
    }
    // Dollar quoting $$...$$ atau $tag$...$tag$
    if (ch === "$") {
      const match = /^\$[A-Za-z_][A-Za-z0-9_]*\$|^\$\$/.exec(sql.slice(i));
      if (match) {
        const tag = match[0];
        const end = sql.indexOf(tag, i + tag.length);
        if (end >= 0) {
          current += sql.slice(i, end + tag.length);
          i = end + tag.length;
          continue;
        }
      }
    }
    if (ch === ";") {
      push();
      i += 1;
      continue;
    }
    current += ch;
    i += 1;
  }
  push();
  return statements;
}
