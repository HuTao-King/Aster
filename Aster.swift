import SwiftUI
import WebKit
import UIKit

@main
struct AsterApp: App {
    var body: some Scene {
        WindowGroup { PlayerLibrary().preferredColorScheme(.dark) }
    }
}
struct PlayerLibrary: UIViewRepresentable {
    func makeCoordinator() -> Bridge { Bridge() }
    func makeUIView(context: Context) -> WKWebView {
        let cfg = WKWebViewConfiguration()
        cfg.allowsInlineMediaPlayback = true
        cfg.mediaTypesRequiringUserActionForPlayback = []
        cfg.preferences.javaScriptCanOpenWindowsAutomatically = false
        cfg.userContentController.addScriptMessageHandler(context.coordinator, contentWorld: .page, name: "aster")
        let view = WKWebView(frame: .zero, configuration: cfg)
        view.navigationDelegate = context.coordinator
        view.isOpaque = false
        view.backgroundColor = UIColor(red: 0.063, green: 0.063, blue: 0.11, alpha: 1)
        view.scrollView.contentInsetAdjustmentBehavior = .never
        if let page = Bundle.main.url(forResource: "index", withExtension: "html"),
           let html = try? String(contentsOf: page, encoding: .utf8) {
            view.loadHTMLString(html, baseURL: URL(string: "https://app.hutaoking.aster/"))
        }
        return view
    }
    func updateUIView(_ view: WKWebView, context: Context) {}
    static func dismantleUIView(_ view: WKWebView, coordinator: Bridge) {
        view.configuration.userContentController.removeScriptMessageHandler(forName: "aster", contentWorld: .page)
        view.stopLoading()
    }
    final class Bridge: NSObject, WKNavigationDelegate, WKScriptMessageHandlerWithReply {
        func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction,
                     decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            guard let frame = action.targetFrame, let u = action.request.url else {
                decisionHandler(.cancel); return
            }
            if frame.isMainFrame {
                decisionHandler((u.absoluteString == "about:blank" || u.absoluteString == "https://app.hutaoking.aster/") && action.navigationType == .other ? .allow : .cancel)
            } else {
                let hosts = ["player.bilibili.com", "www.youtube.com", "v.qq.com", "m.v.qq.com", "m.iqiyi.com", "www.iqiyi.com", "player.youku.com"]
                decisionHandler(u.scheme == "https" && hosts.contains(u.host ?? "") ? .allow : .cancel)
            }
        }
        func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage,
                                   replyHandler: @escaping (Any?, String?) -> Void) {
            guard message.frameInfo.isMainFrame, let p = message.body as? [String:String],
                  let number = Int(p["id"] ?? ""), number > 0 else { replyHandler(nil,"参数错误"); return }
            let path: String
            switch p["kind"] {
            case "episodes": path = "view/web/season?season_id=\(number)"
            case "index" where number == 1 || number == 4:
                path = "season/index/result?season_type=\(number)&order=0&sort=0&page=1&pagesize=100&type=1"
            default: replyHandler(nil,"不支持的请求"); return
            }
            guard let url = URL(string:"https://api.bilibili.com/pgc/"+path) else {replyHandler(nil,"地址错误");return}
            var request = URLRequest(url:url,cachePolicy:.reloadIgnoringLocalCacheData,timeoutInterval:15)
            request.setValue("Aster/0.8.0 iOS", forHTTPHeaderField:"User-Agent")
            URLSession.shared.dataTask(with:request) { data,response,_ in
                DispatchQueue.main.async {
                    guard let data = data, data.count < 12000000, (response as? HTTPURLResponse)?.statusCode == 200,
                          let text = String(data:data, encoding:.utf8) else {replyHandler(nil,"获取失败");return}
                    replyHandler(text,nil)
                }
            }.resume()
        }
    }
}
