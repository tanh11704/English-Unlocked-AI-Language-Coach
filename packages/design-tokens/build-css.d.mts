export type ThemeTokens = Record<string, string>;
export type DesignTokens = { light: ThemeTokens; dark: ThemeTokens };
export function generateCss(tokens: DesignTokens): string;
