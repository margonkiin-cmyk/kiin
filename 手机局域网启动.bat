@echo off
chcp 65001 >nul
cd /d "%~dp0"
set PORT=8765

echo ========================================================
echo   番茄图工坊 · 手机局域网访问启动器
echo ========================================================
echo.
echo [提示] 请确保手机和这台电脑连接在同一个 Wi-Fi 下！
echo.

for /f "tokens=2 delims=:" %%a in ('ipconfig ^| findstr /i "IPv4"') do (
    for /f "tokens=* delims= " %%b in ("%%a") do (
        echo   手机浏览器打开： http://%%b:%PORT%/
    )
)
echo   本机浏览器打开： http://127.0.0.1:%PORT%/
echo.
echo [小技巧] 手机打开后点「添加到主屏幕」，就能像 App 一样直接点开用！
echo [关闭方法] 直接关闭本窗口即可停止服务。
echo ========================================================
echo.

where python >nul 2>nul
if %errorlevel%==0 (
    python -m http.server %PORT% --bind 0.0.0.0
    goto :eof
)

where py >nul 2>nul
if %errorlevel%==0 (
    py -m http.server %PORT% --bind 0.0.0.0
    goto :eof
)

where node >nul 2>nul
if %errorlevel%==0 (
    node -e "const http=require('http'),fs=require('fs'),path=require('path');const m={'.html':'text/html;charset=utf-8','.json':'application/json','.js':'application/javascript','.png':'image/png'};http.createServer((req,res)=>{let p=req.url.split('?')[0];if(p==='/')p='/index.html';const f=path.join(process.cwd(),path.normalize(p));fs.readFile(f,(e,d)=>{if(e){res.writeHead(404);res.end('Not found');return;}res.writeHead(200,{'Content-Type':m[path.extname(f)]||'application/octet-stream'});res.end(d);});}).listen(%PORT%,'0.0.0.0',()=>console.log('Node 服务已启动，端口 %PORT%'));"
    goto :eof
)

echo [未检测到 Python 或 Node.js]
echo 你可以直接把本文件夹里的 index.html 发到手机上，用手机浏览器打开，
echo 或者把整个文件夹拖到 https://app.netlify.com/drop 免费生成永久手机网址！
pause
