package AI;
import java.awt.Desktop;
import java.io.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

import org.json.JSONObject;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.*;
import org.openqa.selenium.support.ui.*;

import io.github.bonigarcia.wdm.WebDriverManager;
import okhttp3.*;


class PageData {
    String url;
    String pageName;

    public PageData(String url, String pageName) {
        this.url = url;
        this.pageName = pageName;
    }
}


public class AIpageloadtime {

    // [0] Page Name | [1] URL | [2] Load Time | [3] AI UI Status
    public List<String[]> results = new ArrayList<>();

  
    private static final String OPENAI_API_KEY = "Paste your API KEY HERE";// Api key
    private static final String OPENAI_URL = "https://api.openai.com/v1/chat/completions";

 //Now this is correct
    public WebDriver setup() {
       
    	WebDriverManager.chromedriver().setup();

        ChromeOptions options = new ChromeOptions();
        options.addArguments("--start-maximized");
        return new ChromeDriver(options);
    }

   
    public static void main(String[] args) {

        AIpageloadtime test = new AIpageloadtime();

        List<PageData> pages = new ArrayList<>();
        pages.add(new PageData("PASTE WEBSITE URL", "Give the page name"));
  
       

        String username = "";
        String password = "";

        for (PageData page : pages) {

            WebDriver driver = test.setup();
            
            WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(3000));

            try {
                driver.manage().deleteAllCookies();

                //  Measure REAL load time
                double loadTime = test.loginAndMeasureLoadTime(
                        driver, wait, page.url, username, password);

                //  Capture UI text AFTER full load
                String visibleText = driver.findElement(By.tagName("body")).getText();

                //  AI validates UI readability
                String aiUIStatus = test.validateUIReadabilityWithAI(visibleText);

                test.results.add(new String[]{
                        page.pageName,
                        page.url,
                        String.format("%.2f", loadTime),
                        aiUIStatus
                });

            } catch (Exception e) {
                test.results.add(new String[]{
                        page.pageName,
                        page.url,
                        "Error",
                        "AI Skipped"
                });
            } finally {
                driver.quit();
            }
        }

        test.generateReport();
    }

    // ---------------- LOGIN + LOAD TIME ----------------
    public double loginAndMeasureLoadTime(
            WebDriver driver,
            WebDriverWait wait,
            String url,
            String username,
            String password) {

        driver.get(url);

        wait.until(ExpectedConditions.elementToBeClickable( By.xpath("//button[@type='button'][normalize-space()='Login']"))).click();
               

        wait.until(ExpectedConditions.elementToBeClickable(By.id("EmailID"))) .sendKeys(username);
               

        wait.until(ExpectedConditions.elementToBeClickable(By.id("password"))).sendKeys(password);
                

        WebElement loginSubmitButton = wait.until(ExpectedConditions.elementToBeClickable(By.xpath("//button[@type='submit']")));

                
        //  START TIMER
        long startTime = System.currentTimeMillis();
        loginSubmitButton.click();

        //  WAIT FOR BOTH LOADERS TO FINISH
        waitForRealPageReady(driver, wait);

        // STOP TIMER
        long endTime = System.currentTimeMillis();
        return (endTime - startTime) / 1000.0;
    }

    // ---------------- REAL PAGE READY ----------------
    public void waitForRealPageReady(WebDriver driver, WebDriverWait wait) {

        JavascriptExecutor js = (JavascriptExecutor) driver;

        // 1️⃣ Browser page load
        wait.until(d ->
                js.executeScript("return document.readyState")
                        .equals("complete"));

        // 2️⃣ Internal UI rendering finished
        wait.until(d -> {Long dom1 = (Long) js.executeScript("return document.getElementsByTagName('*').length");
            try { Thread.sleep(800); } catch (InterruptedException ignored) {}Long dom2 = (Long) js.executeScript("return document.getElementsByTagName('*').length");
            return dom1.equals(dom2);
        });

        // 3️⃣ Network / API loader finished
        wait.until(d -> 
        {
            try {
                return (Boolean) js.executeScript(
                        "return window.performance.getEntriesByType('resource')" +
                        ".filter(r => !r.responseEnd).length === 0");
            } catch (Exception e) {
                return true;
            }
        });
    }

    // ---------------- AI UI READABILITY ----------------
    public String validateUIReadabilityWithAI(String visibleText) {

        OkHttpClient client = new OkHttpClient();

        String prompt =
                "You are a senior QA engineer.\n" +
                "Check if the UI text below is fully readable and usable for a real user.\n\n" +
                "Rules:\n" +
                "- Complete and meaningful UI → READABLE\n" +
                "- Blank, partial, broken, error-like → NOT READABLE\n\n" +
                "Respond EXACTLY in format:\n" +
                "READABLE - <short reason>\n" +
                "OR\n" +
                "NOT READABLE - <short reason>\n\n" +
                "UI TEXT:\n" +
                visibleText.substring(0, Math.min(3500, visibleText.length()));

        JSONObject message = new JSONObject();
        message.put("role", "user");
        message.put("content", prompt);

        org.json.JSONArray messages = new org.json.JSONArray();
        messages.put(message);

        JSONObject payload = new JSONObject();
        payload.put("model", "gpt-4o-mini");
        payload.put("messages", messages);
        payload.put("temperature", 0);

        RequestBody body = RequestBody.create(
                payload.toString(),
                MediaType.get("application/json"));

        Request request = new Request.Builder()
                .url(OPENAI_URL)
                .post(body)
                .addHeader("Authorization", "Bearer " + OPENAI_API_KEY)
                .addHeader("Content-Type", "application/json")
                .build();

        try (Response response = client.newCall(request).execute()) {

            if (!response.isSuccessful()) return "AI ERROR";

            JSONObject obj = new JSONObject(response.body().string());
            return obj.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                    .trim();

        } catch (Exception e) {
            return "AI FAILED";
        }
    }

    // ---------------- REPORT ----------------
    public void generateReport() {

        File dir = new File("C:\\Users\\SukhvinderS\\Documents\\Load Time");
        dir.mkdirs();

        File report = new File(dir,
                "AI_Page_Load_Report_" +
                        LocalDateTime.now()
                                .format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) +
                        ".html");

        try (BufferedWriter w = new BufferedWriter(new FileWriter(report))) {

            w.write("<!DOCTYPE html>");
            w.write("<html lang='en'>");
            w.write("<head>");
            w.write("<meta charset='UTF-8'>");
            w.write("<title>Page Load Time Report</title>");

            w.write("<style>");
            w.write("body{margin:0;background:#0f0f0f;color:#e0e0e0;font-family:'Segoe UI',Arial;}");

            /* Header bar (like your photo) */
            w.write(".header{display:flex;align-items:center;background:linear-gradient(90deg,#5e00ff,#7f39fb);padding:18px 30px;}");
            w.write(".header h1{margin:0;font-size:26px;font-weight:600;color:#ffffff;}");

            /* Content */
            w.write(".container{padding:25px;}");

            /* Table */
            w.write("table{width:100%;border-collapse:collapse;margin-top:20px;}");
            w.write("th{background:#2a2a2a;color:#bb86fc;padding:14px;text-align:left;font-size:14px;}");
            w.write("td{padding:12px;border-bottom:1px solid #2e2e2e;font-size:14px;}");
            w.write("tr:hover{background:#1c1c1c;}");

            /* Column styles */
            w.write(".page{color:#ffffff;font-weight:500;}");
            w.write(".url{color:#4caf50;}");
            w.write(".time{color:#ff9800;font-weight:bold;}");

            /* Footer */
            w.write(".footer{text-align:right;color:#888;font-size:12px;margin-top:15px;}");

            w.write("</style>");
            w.write("</head>");

            w.write("<body>");

            /* Header */
            w.write("<div class='header'>");
            w.write("<h1>Page Load Time Report</h1>");
            w.write("</div>");

            /* Content */
            w.write("<div class='container'>");

            w.write("<table>");
            w.write("<tr>");
            w.write("<th>Page Name</th>");
            w.write("<th>URL</th>");
            w.write("<th>Load Time (Seconds)</th>");
            w.write("</tr>");

            for (String[] r : results) {
                w.write("<tr>");
                w.write("<td class='page'>" + r[0] + "</td>");
                w.write("<td class='url'>" + r[1] + "</td>");
                w.write("<td class='time'>" + r[2] + "</td>");
                w.write("</tr>");
            }

            w.write("</table>");

            w.write("<div class='footer'>Generated on " +
                    LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm:ss")) +
                    "</div>");

            w.write("</div>");
            w.write("</body>");
            w.write("</html>");

        } catch (Exception e) {
            e.printStackTrace();
        }

        try {
            Desktop.getDesktop().browse(report.toURI());
        } catch (Exception ignored) {}
    }
}
