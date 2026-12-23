/** Where the page runs. The app build uses platform.inlayer.ts instead. */
export async function platformName(): Promise<string> {
  return "web browser";
}
