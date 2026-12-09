import { Page, TestInfo } from "@playwright/test";
import { createTask, expect, openBoard, test, uniqueTitle } from "./fixtures";

// The same checks on a range of phones: the smallest folded screen, common sizes, a large phone,
// landscape, and a phone zoomed to 200% (half the CSS width, as a low-vision reader would see it).
const PHONES = [
  { name: "Galaxy Z Fold, folded", width: 280, height: 653, scale: 3 },
  { name: "iPhone SE", width: 375, height: 667, scale: 2 },
  { name: "Pixel 7", width: 412, height: 915, scale: 2.625 },
  { name: "iPhone 15 Pro Max", width: 430, height: 932, scale: 3 },
  { name: "iPhone 15 in landscape", width: 852, height: 393, scale: 3 },
  { name: "Pixel 7 zoomed to 200%", width: 206, height: 457, scale: 5.25 },
];

/** Problems a reader would hit on this screen, as readable strings (empty when all is well). */
function layoutProblems(page: Page): Promise<string[]> {
  return page.evaluate(() => {
    const problems: string[] = [];
    const doc = document.documentElement;
    if (doc.scrollWidth > doc.clientWidth + 1) {
      // Name the elements that stick out while their parent still fits: that is where to look.
      const culprits = [...document.body.querySelectorAll("*")]
        .filter((el) => {
          const parent = el.parentElement!.getBoundingClientRect();
          return (
            el.getBoundingClientRect().right > doc.clientWidth + 1 &&
            parent.right <= doc.clientWidth + 1
          );
        })
        .slice(0, 3)
        .map(
          (el) =>
            `${el.tagName.toLowerCase()}${el.className && typeof el.className === "string" ? "." + el.className.trim().split(/\s+/).join(".") : ""}`,
        );
      problems.push(
        `page scrolls sideways (${doc.scrollWidth}px wide on a ${doc.clientWidth}px screen; sticking out: ${culprits.join(", ")})`,
      );
    }
    // Inside a sideways scroller (a table, a column strip) things are meant to run off screen.
    const inScroller = (el: Element) => {
      for (
        let p = el.parentElement;
        p && p !== document.body;
        p = p.parentElement
      ) {
        const x = getComputedStyle(p).overflowX;
        if (x === "auto" || x === "scroll") return true;
      }
      return false;
    };
    // WCAG 2.5.8 exempts links inside a sentence.
    const inSentence = (el: Element) =>
      getComputedStyle(el).display === "inline" &&
      (el.parentElement?.textContent ?? "").trim().length >
        (el.textContent ?? "").trim().length + 5;
    const label = (el: Element) =>
      (el.getAttribute("aria-label") || el.textContent || el.tagName)
        .trim()
        .replace(/\s+/g, " ")
        .slice(0, 40);
    for (const el of document.querySelectorAll(
      "button, a[href], input, select, textarea",
    )) {
      const r = el.getBoundingClientRect();
      const style = getComputedStyle(el);
      if (
        r.width <= 1 ||
        r.height <= 1 ||
        style.visibility === "hidden" ||
        style.opacity === "0"
      )
        continue;
      if (!inScroller(el) && (r.left < -1 || r.right > innerWidth + 1)) {
        problems.push(`"${label(el)}" is cut off at the side`);
      }
      if (
        el.matches("button, a[href]") &&
        !inSentence(el) &&
        (r.width < 24 || r.height < 24)
      ) {
        problems.push(
          `"${label(el)}" is too small to tap (${Math.round(r.width)}x${Math.round(r.height)})`,
        );
      }
    }
    return problems;
  });
}

async function checkScreen(
  page: Page,
  info: TestInfo,
  name: string,
): Promise<void> {
  await info.attach(name, {
    body: await page.screenshot(),
    contentType: "image/png",
  });
  expect(await layoutProblems(page), name).toEqual([]);
}

const phoneUse = (phone: (typeof PHONES)[number]) => ({
  viewport: { width: phone.width, height: phone.height },
  deviceScaleFactor: phone.scale,
  isMobile: true,
  hasTouch: true,
});

for (const phone of PHONES) {
  test.describe(phone.name, () => {
    test.use(phoneUse(phone));

    test("the sign-in page fits the screen", async ({ page }, info) => {
      await page.addInitScript(() =>
        localStorage.setItem("taskflow-lang", "en"),
      );
      await page.goto("/login");
      await expect(page.getByRole("button", { name: "Sign in" })).toBeVisible();
      await checkScreen(page, info, "sign in");
    });

    test("the board, its dialogs and the activity log fit the screen", async ({
      signedIn: page,
    }, info) => {
      await openBoard(page);
      await createTask(page, uniqueTitle("Phone check"));
      await checkScreen(page, info, "board");

      await page.getByRole("button", { name: "New task" }).first().click();
      await expect(
        page.getByRole("dialog", { name: "Create a task" }),
      ).toBeVisible();
      await checkScreen(page, info, "new task dialog");
      await page.keyboard.press("Escape");

      await page.getByRole("button", { name: "Settings" }).click();
      await expect(
        page.getByRole("dialog", { name: "Board settings" }),
      ).toBeVisible();
      await checkScreen(page, info, "settings dialog");
      await page.keyboard.press("Escape");

      await page.goto("/activity");
      await expect(page.getByRole("heading", { level: 1 })).toBeVisible();
      await checkScreen(page, info, "activity");
    });
  });
}
