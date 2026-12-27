/**
 * Real CSV (Excel-compatible UTF-8 BOM for Arabic) & Printable PDF export helpers.
 */
window.NAGDA_EXPORT = {
  downloadCsv(filename, headers, rows) {
    const escapeCell = (val) => {
      const str = String(val ?? "").replace(/"/g, '""');
      return `"${str}"`;
    };
    const lines = [headers.map(escapeCell).join(",")];
    rows.forEach((row) => lines.push(row.map(escapeCell).join(",")));
    const csvContent = "\uFEFF" + lines.join("\r\n");
    const blob = new Blob([csvContent], { type: "text/csv;charset=utf-8;" });
    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");
    link.href = url;
    link.download = filename.endsWith(".csv") ? filename : `${filename}.csv`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
  },

  printReport() {
    window.print();
  },
};
