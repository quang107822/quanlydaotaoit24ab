import re

def convert_sql(input_path, output_path):
    # Try reading as utf-16, fallback to utf-8 if needed
    try:
        with open(input_path, "r", encoding="utf-16") as f:
            content = f.read()
    except UnicodeError:
        with open(input_path, "r", encoding="utf-8") as f:
            content = f.read()

    # Remove USE [it24ab]; GO
    content = re.sub(r"(?i)USE\s+\[?it24ab\]?;\s*", "", content)
    content = re.sub(r"(?i)\bGO\b", "", content)

    # Replace [dbo].[table_name] with table_name
    content = re.sub(r"\[dbo\]\.\[([^\]]+)\]", r"\1", content)
    content = re.sub(r"\[dbo\]\.([a-zA-Z_0-9]+)", r"\1", content)

    # Remove square brackets around identifiers if any
    # e.g. [column_name] -> column_name
    # Be careful not to replace inside strings. But here we can do a targeted regex or simple replace.
    # Let us replace N'...' with '...'
    content = re.sub(r"\bN'", "'", content)

    # Convert CAST('2026-06-24' AS Date) -> '2026-06-24'::date
    content = re.sub(r"(?i)CAST\s*\(\s*'([^']+)'\s+AS\s+Date\s*\)", r"'\1'::date", content)
    # Convert CAST('2026-08-01T00:00:00.0000000' AS DateTime2) -> '2026-08-01 00:00:00'::timestamp
    content = re.sub(r"(?i)CAST\s*\(\s*'([^']+)'\s+AS\s+DateTime2\s*\)", r"'\1'::timestamp", content)
    content = re.sub(r"(?i)CAST\s*\(\s*'([^']+)'\s+AS\s+DateTime\s*\)", r"'\1'::timestamp", content)

    with open(output_path, "w", encoding="utf-8") as f:
        f.write(content)
    print("Successfully converted", input_path, "to", output_path)

convert_sql("database/it24ab.sql", "database/it24ab_postgresql.sql")
convert_sql("database/it24ab_svgv.sql", "database/it24ab_svgv_postgresql.sql")
