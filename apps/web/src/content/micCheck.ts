// Nội dung học, không thuộc messages i18n nên không đổi theo locale giao diện.
// `text` là câu tiếng Anh (ngôn ngữ đích); `meaning` là nghĩa tiếng Việt (ngôn ngữ nguồn của người học).
export const micCheckSample = {
  text: "Hello, my name is …",
  lang: "en",
  meaning: { text: "Xin chào, tôi tên là …", lang: "vi" },
} as const;
