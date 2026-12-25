/** A small but real PDF that says what it is. */
export function pdf(name: string, text: string) {
  const content = `BT /F1 18 Tf 40 220 Td (${text}) Tj ET`;
  const objects = [
    '<</Type/Catalog/Pages 2 0 R>>',
    '<</Type/Pages/Kids[3 0 R]/Count 1>>',
    '<</Type/Page/Parent 2 0 R/MediaBox[0 0 420 300]/Contents 4 0 R/Resources<</Font<</F1 5 0 R>>>>>>',
    `<</Length ${content.length}>>stream\n${content}\nendstream`,
    '<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>',
  ];
  const body = objects.map((object, index) => `${index + 1} 0 obj${object}endobj\n`).join('');
  const file = `%PDF-1.4\n${body}trailer<</Size 6/Root 1 0 R>>\n%%EOF`;
  return { name, mimeType: 'application/pdf', buffer: Buffer.from(file, 'latin1') };
}
