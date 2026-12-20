"use client";

import { useEffect, useState } from "react";
import { api } from "@/api/client";

export default function HomePage() {
  const [result, setResult] = useState<string>("Đang gọi API...");

  useEffect(() => {
    const missingId = "00000000-0000-0000-0000-000000000000";
    api
      .GET("/api/v1/users/{id}", { params: { path: { id: missingId } } })
      .then(({ data, error }) => {
        if (data) {
          setResult(`User: ${data.displayName}`);
        } else if (error) {
          setResult(`errorCode: ${error.errorCode ?? "unknown"}`);
        }
      })
      .catch((err: unknown) => {
        setResult(`Lỗi kết nối backend: ${String(err)}`);
      });
  }, []);

  return (
    <main className="flex min-h-screen flex-col items-center justify-center p-8">
      <h1 className="text-2xl font-bold">English Unlocked</h1>
      <p className="mt-4 text-sm text-gray-600">{result}</p>
    </main>
  );
}
