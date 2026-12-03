"""UI 冒烟检查 + 截图（作业四：AI 功能页面）

用 Selenium 无头 Edge 打开页面，收集控制台错误并截图。
登录态通过写入 localStorage 的 token 模拟（避免验证码干扰自动化）。
"""
import json
import os
import sys
import time

from selenium import webdriver
from selenium.webdriver.common.by import By
from selenium.webdriver.edge.options import Options
from selenium.webdriver.support.ui import WebDriverWait

BASE = "http://localhost:8080/app"
SHOT_DIR = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "docs", "截图")

ADMIN_TOKEN = "testtoken0000000000000000000000000000000000000000000000000001"
OPERATOR_TOKEN = "testtoken0000000000000000000000000000000000000000000000000002"


def new_driver():
    options = Options()
    options.add_argument("--headless=new")
    options.add_argument("--disable-gpu")
    options.add_argument("--no-sandbox")
    options.add_argument("--window-size=1440,1080")
    options.add_argument("--lang=zh-CN")
    options.set_capability("goog:loggingPrefs", {"browser": "ALL"})
    return webdriver.Edge(options=options)


def login(driver, token):
    driver.get(BASE + "/index.html")
    driver.execute_script("window.localStorage.setItem('library.token', arguments[0]);", token)
    driver.get(BASE + "/home.html")
    WebDriverWait(driver, 20).until(
        lambda d: d.find_elements(By.CSS_SELECTOR, ".func-card") and len(d.find_elements(By.CSS_SELECTOR, ".func-card")) > 0
    )


def shot(driver, name):
    path = os.path.join(SHOT_DIR, name)
    driver.save_screenshot(path)
    print("screenshot:", path)


def console_errors(driver):
    errors = []
    try:
        for entry in driver.get_log("browser"):
            if entry.get("level") in ("SEVERE", "ERROR"):
                errors.append(entry.get("message", "")[:300])
    except Exception as exc:  # 某些驱动不支持
        errors.append("console-log-unavailable: %s" % exc)
    return errors


def main():
    os.makedirs(SHOT_DIR, exist_ok=True)
    driver = new_driver()
    problems = []
    try:
        # ===== 操作员视角：图书列表（AI 标签 / 位置） + 新增图书 AI 自动分类 =====
        login(driver, OPERATOR_TOKEN)
        driver.get(BASE + "/books.html")
        WebDriverWait(driver, 40).until(lambda d: d.find_elements(By.CSS_SELECTOR, "table.table tbody tr"))
        time.sleep(1.5)
        shot(driver, "26-图书列表-AI标签与位置.png")
        problems += console_errors(driver)

        driver.get(BASE + "/books.html?focus=add")
        WebDriverWait(driver, 40).until(lambda d: d.find_elements(By.CSS_SELECTOR, ".modal .form-grid"))
        inputs = driver.find_elements(By.CSS_SELECTOR, ".modal .form-grid input.input")
        inputs[0].send_keys("流畅的Python")
        inputs[1].send_keys("Luciano Ramalho")
        inputs[3].send_keys("人民邮电出版社")
        desc = driver.find_elements(By.CSS_SELECTOR, ".modal .form-grid input.input")
        desc[len(desc) - 3].send_keys("深入讲解Python高级特性与惯用写法")
        driver.find_element(By.CSS_SELECTOR, ".modal button.btn-primary.btn-sm").click()
        WebDriverWait(driver, 120).until(lambda d: d.find_elements(By.CSS_SELECTOR, ".modal .alert.alert-info .tag-chip"))
        time.sleep(1.0)
        shot(driver, "27-新增图书-AI自动分类.png")
        problems += console_errors(driver)

        # ===== 管理员视角：智能搜索、规则页、AI 助手 =====
        driver.execute_script("window.localStorage.clear();")
        login(driver, ADMIN_TOKEN)
        time.sleep(1.0)

        # 1) AI 智能搜索
        driver.get(BASE + "/aiSearch.html")
        WebDriverWait(driver, 30).until(lambda d: d.find_elements(By.CSS_SELECTOR, ".ai-hero"))
        box = driver.find_element(By.CSS_SELECTOR, ".ai-search-box input")
        box.clear()
        box.send_keys("适合初学者的 Python 书籍")
        driver.find_element(By.CSS_SELECTOR, ".ai-search-box .go").click()
        WebDriverWait(driver, 90).until(lambda d: d.find_elements(By.CSS_SELECTOR, ".ai-result"))
        time.sleep(1.5)
        shot(driver, "23-AI智能搜索.png")
        problems += console_errors(driver)

        # 2) 图书馆规则 + AI 助手对话
        driver.get(BASE + "/rules.html")
        WebDriverWait(driver, 30).until(lambda d: d.find_elements(By.CSS_SELECTOR, ".rules-section"))
        time.sleep(0.8)
        shot(driver, "24-图书馆规则.png")
        problems += console_errors(driver)

        driver.find_element(By.CSS_SELECTOR, "#aiFab").click()
        time.sleep(0.8)
        input_box = driver.find_element(By.CSS_SELECTOR, "#aiInput")
        input_box.send_keys("借的书逾期了怎么收费？")
        driver.find_element(By.CSS_SELECTOR, "#aiSend").click()
        try:
            WebDriverWait(driver, 180).until(
                lambda d: len(d.find_elements(By.CSS_SELECTOR, "#aiBody .ai-bubble .ai-meta")) >= 2
                and not d.find_elements(By.CSS_SELECTOR, "#aiTyping")
            )
        except Exception as exc:
            print("警告：等待助手回答超时，仍先截图：%s" % exc)
            problems.append("assistant-answer-timeout")
        time.sleep(1.2)
        shot(driver, "25-AI助手对话.png")
        problems += console_errors(driver)
    finally:
        driver.quit()

    print("\n==== 控制台错误 ====")
    if not problems:
        print("无（0 个错误）")
    else:
        for item in problems:
            print("-", item)
    return 0 if not problems else 1


if __name__ == "__main__":
    sys.exit(main())