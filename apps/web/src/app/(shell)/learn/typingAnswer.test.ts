import { expect, it } from "vitest";
import { typingAnswer } from "./typingAnswer";

it.each([
  [" Apple ", "apple", "exact", "", ""],
  ["aple", "apple", "near", "", "p"],
  ["applee", "apple", "near", "e", ""],
  ["appla", "apple", "near", "a", "e"],
  ["bok", "book", "incorrect", "", "o"],
  ["appel", "apple", "incorrect", "el", "le"],
])("%s → %s", (typed, lemma, result, removed, added) => {
  const answer = typingAnswer(typed, lemma);
  expect(answer.result).toBe(result);
  expect(answer.typed.change).toBe(removed);
  expect(answer.expected.change).toBe(added);
});
