import { type NextRequest, NextResponse } from "next/server";
import { clearSessionCookies, rejectCrossOrigin } from "@/bff/http";

// Tạm thời chỉ xóa cookie: backend chưa có endpoint thu hồi refresh token (AC3 của EUALC-24).
export async function POST(request: NextRequest) {
  const rejected = rejectCrossOrigin(request);
  if (rejected) return rejected;

  const response = new NextResponse(null, { status: 204 });
  clearSessionCookies(response);
  return response;
}
