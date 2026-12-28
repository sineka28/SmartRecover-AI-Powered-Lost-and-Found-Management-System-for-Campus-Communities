import { useEffect, useState } from "react";
import api from "../services/api";

/**
 * Fetches protected uploaded images with the JWT Authorization header
 * and renders them via an object URL (cleaned up on unmount).
 */
function AuthImage({ src, alt, style }) {
  const [objectUrl, setObjectUrl] = useState(null);

  useEffect(() => {
    if (!src) {
      setObjectUrl(null);
      return;
    }
    if (src.startsWith("blob:") || src.startsWith("data:")) {
      setObjectUrl(src);
      return;
    }

    let cancelled = false;
    let createdUrl = null;

    // Normalize relative path against axios /api baseURL
    const requestPath = src.startsWith("/api/")
      ? src.substring(4)
      : src.startsWith("/uploads/")
      ? `/files/${src.substring("/uploads/".length)}`
      : src;

    api
      .get(requestPath, { responseType: "blob" })
      .then((res) => {
        if (cancelled) return;
        createdUrl = URL.createObjectURL(res.data);
        setObjectUrl(createdUrl);
      })
      .catch(() => {
        if (!cancelled) setObjectUrl(null);
      });

    return () => {
      cancelled = true;
      if (createdUrl) {
        URL.revokeObjectURL(createdUrl);
      }
    };
  }, [src]);

  if (!objectUrl) return null;
  return <img src={objectUrl} alt={alt} style={style} />;
}

export default AuthImage;
