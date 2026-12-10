# 文獻：把問句轉成法文會不會更精確？（2026-12-10）

由一個 agent 上網查（讀過摘要或原文），標「未核對」的進論文前要回原文確認。

## 結論

- 語言學沒有「法文本身比較精確」的證據；這個說法被當成語言迷思。
- 找不到用法文當中介語言來消除歧義、提高精確度的 NLP 研究。
- 有研究基礎的是「先翻成英文再判斷」（translate-test、self-translate），但效果看模型與任務；翻譯本身也會把「誰對誰做了什麼」翻錯，這正是方向判定要的東西。

## 1. 語言學與歷史

- 「不清楚的就不是法文」出自 Rivarol 1784 年談法文普世性的文章，論點是法文的主詞—動詞—受詞語序讓意思清楚；更早可追溯到 17 世紀的 Bouhours。[1][2]
- Bauer & Trudgill 編的 *Language Myths*（1998）第 4 章，Lodge〈French is a logical language〉，就是在反駁這個說法，指出這種名聲和法國的國族認同綁在一起。[3] Trudgill 另文：語言不是邏輯系統，法文的語法性別和拼字一樣不規則。[4]
- Coupé 等人（2019）量了 17 種語言：每秒傳遞的資訊量都在約 39 bits，每個音節資訊少的語言就講得比較快。[5] 「語言複雜度是否相等」學界仍在爭論，沒有共同的量法。[6]
- 法文在法律與外交上的地位是慣例，不是語言性質：歐盟法院用法文評議、判決原則上用法文起草，法院自己說是「歷史因素」[7]；1919 年凡爾賽條約法英兩版同樣有效，法文從此不再是外交上唯一的語言。[9]
- **沒找到出處**：「法文被動句用 par 明確標出施事者」這類具體語法優勢。

## 2. 先翻譯再理解

- Etxaniz 等人（NAACL 2024）：模型先把輸入翻成英文再作答（self-translate），五個任務都比直接用原文好；但外部翻譯系統通常又比模型自己翻好。[10]
- Huang 等人（Findings of EMNLP 2023）：XLT prompt 要模型先用英文重述問題，多語任務有提升。[11]
- Wendler 等人（ACL 2024）：Llama-2 中間層的概念空間偏向英文。[12] 這是英文當中介的理由，和法文無關。
- 反面：Liu 等人（NAACL 2025）翻成英文對以英文為主的模型有效，但不是普遍最好 [13]；Artetxe 等人（EMNLP 2023）最好的做法依任務而定 [14]；用模型較弱的語言當中介會變差 [15]。
- 翻譯會帶進錯誤：Wu & Fung（2009）指出機器翻譯很多明顯的錯是語意角色搞混（誰對誰做了什麼）[16]；Iyer 等人（WMT 2023）LLM 翻譯歧義句仍會選錯意思 [17]。

## 3. 中文

- Li & Thompson（1976）把華語歸為話題優先語言 [18]：句首的話題不一定是施事者（「X 的流量是從哪些服務打進來的」）。
- 中文常省略代名詞，翻成英文時要補回來，補錯就錯 [19]。
- Ma 等人（LREC 2026）：機器翻譯與 LLM 會照來源句的語態翻，中翻英時和人類譯者的語態一致度較低 [20]。
- 中文語意角色標註的瓶頸在句法剖析 [21]。
- **沒找到**：專門檢驗「中文翻成英文能不能讓模型更正確分出誰呼叫誰」的研究——這次的平行實驗剛好可以補這一塊。

## 參考文獻

[1] Rivarol 名句出處：https://www.linternaute.fr/citation/6048/ce-qui-n-est-pas-clair-n-est-pas-francais-----antoine-de-rivarol/
[2] Bouhours 的淵源：https://journals.sub.uni-hamburg.de/apropos/article/download/1684/1596/4631 ；https://escholarship.mcgill.ca/downloads/9p290c97h?locale=en
[3] Lodge, A. "French is a logical language." In L. Bauer & P. Trudgill (eds.), *Language Myths*, Penguin, 1998. 目錄：https://www-users.york.ac.uk/~ss44/books/pages/b/LaurieBauer.htm （章節全文未讀到）
[4] Trudgill, P. (2020-03-07), The New European：https://www.thenewworld.co.uk/brexit-news-peter-trudgill-on-languages-and-logic-71696/
[5] Coupé, Oh, Dediu, Pellegrino (2019). Different languages, similar encoding efficiency. *Science Advances* 5(9) eaaw2594：https://pmc.ncbi.nlm.nih.gov/articles/PMC6984970
[6] Sampson, Gil, Trudgill (eds.) (2009). *Language Complexity as an Evolving Variable*, OUP：https://academic.oup.com/book/48573
[7] CJEU Multilingualism Policy：https://curia.europa.eu/site/jcms/qua1_6243/en/multilingualism-policy
[8] 歐盟監察使決定（未逐字核對）：https://www.ombudsman.europa.eu/es/decision/en/167977
[9] 凡爾賽條約的語言，Université Laval：https://axl.cefan.ulaval.ca/francophonie/versailles_1919.htm
[10] Etxaniz, Azkune, Soroa, Lopez de Lacalle, Artetxe (2024). Do Multilingual Language Models Think Better in English? NAACL：https://aclanthology.org/2024.naacl-short.46
[11] Huang et al. (2023). Not All Languages Are Created Equal in LLMs. Findings of EMNLP：https://aclanthology.org/2023.findings-emnlp.826
[12] Wendler, Veselovsky, Monea, West (2024). Do Llamas Work in English? ACL：https://aclanthology.org/2024.acl-long.820
[13] Liu, Zhang, Zhao, Luu, Bing (2025). NAACL：https://arxiv.org/abs/2403.10258
[14] Artetxe et al. (2023). EMNLP：https://aclanthology.org/2023.emnlp-main.399 （作者名單未核對）
[15] Zhang et al. (2023). PLUG, arXiv：https://arxiv.org/abs/2311.08711 （結論來自搜尋摘錄，未讀全文）
[16] Wu & Fung (2009). NAACL-HLT：https://aclanthology.org/www.mt-archive.info/NAACL-HLT-2009-Wu.pdf
[17] Iyer, Chen, Birch (2023). WMT：https://aclanthology.org/2023.wmt-1.44
[18] Li & Thompson (1976). Subject and topic: a new typology of language. In *Subject and Topic*, Academic Press, 457–489.
[19] Wang, Tu, Zhang, Li, Way, Liu (2016). NAACL：https://aclanthology.org/N16-1113/
[20] Ma, Pastells, Farrús, Taulé (2026). LREC：https://arxiv.org/abs/2603.15227
[21] Xue (2008). Labeling Chinese predicates with semantic roles. *Computational Linguistics*（只讀到摘錄）
