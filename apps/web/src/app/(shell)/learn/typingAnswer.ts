const segmenter = new Intl.Segmenter("en", { granularity: "grapheme" });

function letters(value: string) {
  return Array.from(segmenter.segment(value.trim().normalize()), ({ segment }) => segment);
}

export function typingAnswer(input: string, lemma: string) {
  const typed = letters(input);
  const expected = letters(lemma);
  const same = (i: number, j: number) => typed[i].toLowerCase() === expected[j].toLowerCase();

  // Distance <= 1 iff at most one grapheme remains on either side after
  // stripping the shared prefix and non-overlapping suffix.
  let start = 0;
  let a = typed.length;
  let b = expected.length;
  while (start < Math.min(a, b) && same(start, start)) start++;
  while (a > start && b > start && same(a - 1, b - 1)) {
    a--;
    b--;
  }

  const width = Math.max(a, b) - start;
  const result = width === 0 ? "exact" : width === 1 && expected.length >= 5 ? "near" : "incorrect";
  function split(chars: string[], end: number) {
    return {
      prefix: chars.slice(0, start).join(""),
      change: chars.slice(start, end).join(""),
      suffix: chars.slice(end).join(""),
    };
  }
  return { result, typed: split(typed, a), expected: split(expected, b), width } as const;
}
