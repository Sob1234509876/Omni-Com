-- BTBMS / ωMN / ω-Y 三向互译，取自 Python 参考实现 134258a.py，覆盖 [0, V(ω²))。
-- 文本约定：BTBMS / ωMN 是括号列写法，ω-Y 是裸逗号分隔的正整数。
-- 错误：超出覆盖范围 -> kRangeError，其余解析失败 -> kParseError；空串也算解析失败，
-- 这点与 Python 参考有意不同。全程 Integer，不依赖定宽溢出。
module OmegaY.Translator.BtbmsOmn
  ( btbmsToOmn
  , omnToBtbms
  , btbmsToOmegaY
  , omegaYToBtbms
  , omegaYToOmn
  , omnToOmegaY
  ) where

import Control.Monad (foldM)
import Data.Bits ((.&.), (.|.), shiftL, shiftR)
import Data.List (dropWhileEnd, intercalate, sortOn)
import Data.Maybe (fromMaybe, listToMaybe)
import OmegaY.Translator.Types (kParseError, kRangeError)
import OmegaY.Safe (headDef, tailDef, headMaybe)

-- 内部错误通道：ErrParse 对应 Python ValueError / 解析失败；ErrRange 对应 OutOfRange。

data Err = ErrParse | ErrRange
  deriving (Eq)

errText :: Err -> String
errText ErrParse = kParseError
errText ErrRange = kRangeError

-- Block = (v, t)：omega 块的有限行值序列 v + 尾系数 t；MultiCol = [Block] 是一列的分层
-- 表示。BtExpr / MnExpr 都是 (父列, 高度或 sep) 的列列表。

type Block = ([Integer], Integer)
type MultiCol = [Block]

data BtEntry = BtEntry
  { beParent :: Integer
  , beHeight :: BtExpr
  }
  deriving (Eq)

type BtCol = [BtEntry]
type BtExpr = [BtCol]
type MnEntry = (Integer, Integer)
type MnExpr = [[MnEntry]]
type ParentBlock = ([Int], Maybe Int)
type ParentCol = [ParentBlock]
type Parents = [ParentCol]

boundBtbms :: String
boundBtbms = "(0)(1^(2)(2))"

boundOmn :: String
boundOmn = "()(,,1)(,2)(,1)(,4,,4)(,5,,4)"

boundBt :: BtExpr
boundBt = case parseBt boundBtbms of
  Right v -> v
  Left _ -> []

boundMn :: MnExpr
boundMn = case parseMn boundOmn of
  Right v -> v
  Left _ -> []

-- 安全小工具

at :: [a] -> Int -> Maybe a
at xs i = listToMaybe (drop i xs)

blkAt :: MultiCol -> Int -> Block
blkAt c i = fromMaybe ([], 0) (at c i)

parenAt :: Parents -> Int -> Int -> ParentBlock
parenAt ps p b = fromMaybe ([], Nothing) (at ps p >>= \c -> at c b)

readDigits :: String -> Integer
readDigits = foldl (\a c -> a * 10 + fromIntegral (fromEnum c - fromEnum '0')) 0

isDigitC :: Char -> Bool
isDigitC c = c >= '0' && c <= '9'

bitLen :: Integer -> Int
bitLen 0 = 0
bitLen n = 1 + bitLen (n `shiftR` 1)

cmpList :: (a -> a -> Ordering) -> [a] -> [a] -> Ordering
cmpList _ [] [] = EQ
cmpList _ [] _ = LT
cmpList _ _ [] = GT
cmpList f (x : xs) (y : ys) = case f x y of
  EQ -> cmpList f xs ys
  o -> o

cmpPair :: Ordering -> Ordering -> Ordering
cmpPair EQ o = o
cmpPair o _ = o

-- 解析器

parseBt :: String -> Either Err BtExpr
parseBt s =
  case forest 0 0 s of
    Right (cols, pos)
      | pos == length s -> Right cols
      | otherwise -> Left ErrParse
    Left e -> Left e

forest :: Int -> Int -> String -> Either Err (BtExpr, Int)
forest left pos0 s = go pos0 []
  where
    n = length s
    go p cols =
      if take 1 (drop p s) /= "("
        then Right (reverse cols, p)
        else
          let p1 = p + 1
              j = left + length cols
           in parseEntries p1 j s [] >>= \(ents, p2) ->
                if take 1 (drop p2 s) /= ")"
                  then Left ErrParse
                  else
                    let p3 = p2 + 1
                        ents' = if ents == [BtEntry (-1) []] then [] else ents
                    in if any (\e -> beParent e < 0) ents'
                      then Left ErrParse
                      else
                        if left /= 0 && (maybe True (\e -> beParent e < fromIntegral (left - 1)) (headMaybe ents'))
                          then Left ErrParse
                          else go p3 (ents' : cols)

parseEntries :: Int -> Int -> String -> [BtEntry] -> Either Err ([BtEntry], Int)
parseEntries p j s acc =
  if take 1 (drop p s) == ")"
    then Right (reverse acc, p)
    else
      let digits = takeWhile isDigitC (drop p s)
          p1 = p + length digits
       in if null digits
            then Left ErrParse
            else
              let parent = readDigits digits - 1
               in if parent >= fromIntegral j
                    then Left ErrParse
                    else
                      if take 1 (drop p1 s) == "^"
                        then
                          let p2 = p1 + 1
                           in if take 1 (drop p2 s) /= "("
                                then Left ErrParse
                                else do
                                  (h, p3) <- forest (j + 1) p2 s
                                  entryCont p3 (BtEntry parent h : acc)
                        else entryCont p1 (BtEntry parent [] : acc)
  where
    entryCont p acc =
      if take 1 (drop p s) == ","
        then parseEntries (p + 1) j s acc
        else Right (reverse acc, p)

parseMn :: String -> Either Err MnExpr
parseMn s = go 0 []
  where
    n = length s
    go p cols
      | p >= n = Right (reverse cols)
      | take 1 (drop p s) /= "(" = Left ErrParse
      | otherwise = entries (p + 1) cols []
    entries p cols acc
      | p >= n = Left ErrParse
      | take 1 (drop p s) == ")" = go (p + 1) (reverse acc : cols)
      | otherwise =
          let commas = takeWhile (== ',') (drop p s)
              p1 = p + length commas
              digits = takeWhile isDigitC (drop p1 s)
              p2 = p1 + length digits
           in if null digits
                then Left ErrParse
                else
                  let parent = readDigits digits - 1
                      sep = fromIntegral (max 0 (length commas - 1))
                   in if not (0 <= parent && parent < fromIntegral (length cols))
                        then Left ErrParse
                        else entries p2 cols ((parent, sep) : acc)

-- 序列化

showBt :: BtExpr -> String
showBt = concatMap showCol
  where
    showCol c = "(" ++ (if null c then "0" else intercalate "," (map showEntry c)) ++ ")"
    showEntry e =
      show (beParent e + 1)
        ++ (if null (beHeight e) then "" else "^" ++ showBt (beHeight e))

showMn :: MnExpr -> String
showMn = concatMap showCol
  where
    showCol c = "(" ++ concatMap showEntry c ++ ")"
    showEntry (p, d) = replicate (fromIntegral d + 1) ',' ++ show (p + 1)

-- MultiCol 代数

norm :: [Block] -> MultiCol
norm blocks =
  let out = map (\(v, t) -> (dropWhileEnd (== t) v, t)) blocks
      out' = dropWhileEnd (\b -> b == ([], 0)) out
   in if null out' then [([], 0)] else out'

val :: MultiCol -> Int -> Int -> Integer
val c b r = case blkAt c b of
  (vb, tb) -> case at vb r of
    Just v -> v
    Nothing -> tb

tail_ :: MultiCol -> Int -> Integer
tail_ c b = snd (blkAt c b)

cmpMc :: MultiCol -> MultiCol -> Ordering
cmpMc a b = cmpBlocks 0
  where
    nb = max (length a) (length b)
    cmpBlocks blk
      | blk >= nb = EQ
      | otherwise =
          let (va, ta) = blkAt a blk
              (vb, tb) = blkAt b blk
              n = max (length va) (length vb)
           in cmpRows 0 n va ta vb tb
    cmpRows i n va ta vb tb
      | i >= n = cmpPair (compare ta tb) EQ
      | otherwise =
          let xa = case at va i of
                Just v -> v
                Nothing -> ta
              xb = case at vb i of
                Just v -> v
                Nothing -> tb
           in case compare xa xb of
                EQ -> cmpRows (i + 1) n va ta vb tb
                o -> o

seqCmp :: [MultiCol] -> [MultiCol] -> Ordering
seqCmp [] [] = EQ
seqCmp [] _ = LT
seqCmp _ [] = GT
seqCmp (x : xs) (y : ys) = case cmpMc x y of
  EQ -> seqCmp xs ys
  o -> o

inc0 :: MultiCol -> Int -> Either Err MultiCol
inc0 c count =
  let (v0, t0) = blkAt c 0
      out = [val c 0 i + 1 | i <- [0 .. count - 1]] ++ drop count v0
   in Right (norm ((out, t0) : drop 1 c))

dec0 :: MultiCol -> Int -> Maybe Int -> Either Err MultiCol
dec0 c count stop =
  let (v0, t0) = blkAt c 0
   in case stop of
        Just stopN ->
          let out = [val c 0 i - (if i < count then 1 else 0) | i <- [0 .. stopN - 1]]
           in if any (< 0) out
                then Left ErrParse
                else Right (norm [(out, 0)])
        Nothing ->
          let n = max (length v0) count
              out = [val c 0 i - (if i < count then 1 else 0) | i <- [0 .. n - 1]]
           in if any (< 0) out
                then Left ErrParse
                else Right (norm ((out, t0) : drop 1 c))

shift0 :: MultiCol -> Integer -> Either Err MultiCol
shift0 c delta =
  let (v0, t0) = blkAt c 0
   in if null v0 && t0 == 0
        then Right c
        else
          let first = val c 0 0 + delta
              out = first : drop 1 v0
           in if first < 0
                then Left ErrParse
                else Right (norm ((out, t0) : drop 1 c))

shiftBelow :: MultiCol -> Int -> Integer -> Int -> Either Err MultiCol
shiftBelow c b delta rLim
  | b == 0 && rLim <= 1 = shift0 c delta
  | otherwise = norm <$> mapM go (zip [0 ..] c)
  where
    go (i, (v, t))
      | i < b =
          let nv = map (+ delta) v
              nt = if t > 0 then t + delta else 0
           in if nt < 0 || any (< 0) nv
                then Left ErrParse
                else Right (nv, nt)
      | i == b && rLim > 0 =
          let n = max (length v) rLim
              nv = [val c b r + (if r < rLim then delta else 0) | r <- [0 .. n - 1]]
           in if any (< 0) nv
                then Left ErrParse
                else Right (nv, t)
      | otherwise = Right (v, t)

truncOnly :: MultiCol -> Int -> MultiCol
truncOnly c k1 = norm [([val c 0 i | i <- [0 .. k1 - 1]], 0)]

truncAndUnpack :: MultiCol -> Int -> MultiCol
truncAndUnpack c k1 =
  if length c > 1
    then
      let (v1, t1) = blkAt c 1
       in norm (([val c 0 i | i <- [0 .. k1 - 1]] ++ v1, t1) : drop 2 c)
    else norm [([val c 0 i | i <- [0 .. k1 - 1]], 0)]

-- 父项表

toParents :: [MultiCol] -> Either Err Parents
toParents layers = go [] 0
  where
    n = length layers
    go parents j
      | j >= n = Right parents
      | otherwise =
          let blks = layers !! j
           in buildBlocks parents j blks [] 0 >>= \pBlks ->
                go (parents ++ [pBlks]) (j + 1)

    buildBlocks parents j blks pBlks b
      | b >= length blks = Right pBlks
      | otherwise =
          let (vb, tb) = blks !! b
           in buildFp parents j pBlks b vb tb 0 [] >>= \fp ->
                buildWp parents j pBlks b vb tb fp >>= \wp ->
                  buildBlocks parents j blks (pBlks ++ [(fp, wp)]) (b + 1)

    -- 有限行父项链
    buildFp parents j pBlks b vb tb k fp
      | k >= length vb = Right fp
      | otherwise =
          let v = vb !! k
              p0
                | k > 0 = Just (last fp)
                | b == 0 = Just (j - 1)
                | otherwise = case at pBlks (b - 1) of
                    Just (_, wp) -> wp
                    Nothing -> Nothing
           in walkFp parents j b k v p0 >>= \p ->
                buildFp parents j pBlks b vb tb (k + 1) (fp ++ [p])

    walkFp parents j b k v mp = walk 256 mp
      where
        walk _ Nothing = Left ErrParse
        walk n (Just p)
          | p < 0 = Left ErrParse
          | n <= 0 = Left ErrRange
          | val (layers !! p) b k >= v = walk (n - 1) (advanceFp parents b k p)
          | otherwise = Right p

    advanceFp parents b k p
      | k == 0 =
          if b == 0
            then Just (p - 1)
            else case parenAt parents p (b - 1) of
              (_, w) -> w
      | b < length (parents !! p) =
          let (pfp, pwp) = parents !! p !! b
           in if k - 1 < length pfp then Just (pfp !! (k - 1)) else pwp
      | otherwise = Nothing

    -- 弱父（omega 父）链
    buildWp parents j pBlks b vb tb fp =
      if tb <= 0
        then Right Nothing
        else
          let k = length vb
              p0
                | k > 0 = Just (last fp)
                | b == 0 = Just (j - 1)
                | otherwise = case at pBlks (b - 1) of
                    Just (_, wp) -> wp
                    Nothing -> Nothing
           in walkWp parents j b k tb p0 >>= \p -> Right (Just p)

    walkWp parents j b k tb mp = walk 256 mp
      where
        walk _ Nothing = Left ErrParse
        walk n (Just p)
          | p < 0 = Left ErrParse
          | n <= 0 = Left ErrRange
          | otherwise =
              let pt = tail_ (layers !! p) b
                  pvb = case at (layers !! p) b of
                    Just (v, _) -> v
                    Nothing -> []
                  higher =
                    any
                      (\r -> case at pvb r of
                        Just v -> v >= tb
                        Nothing -> False)
                      [k .. length pvb - 1]
               in if pt < tb && not higher
                    then Right p
                    else walk (n - 1) (advanceFp parents b k p)

ancMasks0 :: Parents -> Int -> Int -> Int -> [Integer]
ancMasks0 parents start stop k = go (start + 1) []
  where
    go j masks
      | j >= stop = masks
      | otherwise =
          let (fp0, wp0) = parenAt parents j 0
              step bits r =
                let p = if r - 1 < length fp0 then Just (fp0 !! (r - 1)) else wp0
                    tag = 1 `shiftL` r
                 in case p of
                      Just p'
                        | p' == start
                            || (p' > start && case at masks (p' - start - 1) of
                              Just m -> m .&. tag /= 0
                              Nothing -> False) ->
                            bits .|. tag
                      _ -> bits
              bits1 = foldl step 1 [1 .. k]
           in go (j + 1) (masks ++ [bits1])

rowKAncIs0 :: Parents -> Int -> Int -> Int -> Bool
rowKAncIs0 parents idx k target = walk 256 (Just idx)
  where
    walk _ Nothing = False
    walk n (Just p)
      | n <= 0 = False
      | p <= target = p == target
      | otherwise =
          let (fp0, wp0) = parenAt parents p 0
              np = if k < length fp0 then Just (fp0 !! k) else wp0
           in walk (n - 1) np

-- 块级展开与逆

eqMc :: MultiCol -> MultiCol -> Bool
eqMc a b = cmpMc a b == EQ

tryCollapseRepl :: [MultiCol] -> MultiCol -> Int -> Int -> Bool -> Either Err [MultiCol]
tryCollapseRepl repl0 yHead b kb isFinStage = go repl0 True
  where
    y0 = val yHead 0 0
    rChk = if b == 0 && kb == 0 then 1 else kb

    go repl changed
      | not changed = Right repl
      | otherwise =
          scan repl 2 >>= \m -> case m of
            Nothing -> Right repl
            Just repl' -> go repl' True

    scan repl bi
      | bi >= length repl = Right Nothing
      | otherwise =
          let cb = repl !! bi
              candidates = [ (lvl, 0) | lvl <- [0 .. b] ]
              candidates' =
                if kb > 0
                  then candidates ++ [ (b, rl) | rl <- [1 .. kb], (b, rl) `notElem` candidates ]
                  else candidates
           in tryCands repl bi cb candidates' >>= \mc -> case mc of
                Just repl' -> Right (Just repl')
                Nothing -> scan repl (bi + 1)

    tryCands repl bi cb [] = Right Nothing
    tryCands repl bi cb ((lvl, rLim) : rest) =
      let delta
            | lvl == 0 && rLim <= 1 = val cb 0 0 - y0
            | rLim > 0 = val cb lvl (rLim - 1) - val yHead lvl (rLim - 1)
            | otherwise = tail_ cb (lvl - 1) - tail_ yHead (lvl - 1)
       in if delta <= 0
            then tryCands repl bi cb rest
            else case shiftBelow yHead lvl delta rLim of
              Left e -> Left e
              Right shifted
                | not (eqMc cb shifted) -> tryCands repl bi cb rest
                | otherwise ->
                    let l = bi
                     in if bi + l >= length repl
                          then tryCands repl bi cb rest
                          else
                            let matchSeq =
                                  [ shiftBelow (repl !! t) lvl delta rLim | t <- [0 .. l - 1] ]
                             in case sequence matchSeq of
                                  Left e -> Left e
                                  Right shiftedSeq
                                    | take l (drop bi repl) /= shiftedSeq ->
                                        tryCands repl bi cb rest
                                    | otherwise ->
                                        let cNext = repl !! (bi + l)
                                         in if val cNext 0 0 <= val (repl !! (bi + l - 1)) 0 0
                                              then tryCands repl bi cb rest
                                              else
                                                let ok = checkOk cNext
                                                 in if not ok
                                                      then tryCands repl bi cb rest
                                                      else
                                                        let stopC = stopCol repl bi l cb
                                                         in case unshiftTail repl bi l stopC lvl delta rLim of
                                                              Left e -> Left e
                                                              Right repl' -> Right (Just repl')
      where
        checkOk cNext =
          let baseOk
                | rLim == 0 =
                    any
                      (\trig ->
                        trig < length cNext
                          && length cNext <= b + 1
                          && tail_ cNext trig > tail_ yHead trig)
                      [lvl .. b - 1]
                | otherwise = False
           in if baseOk
                then True
                else
                  if isFinStage
                    then
                      length cNext == b + 1
                        && tail_ cNext b == 0
                        && length (fst (cNext !! b)) == kb + 1
                        && fst (cNext !! b) !! kb > fst (yHead !! b) !! kb
                    else length cNext <= b + 1 && val cNext b rChk > 1

        stopCol repl bi l cb =
          let go stopC
                | stopC < length repl && val (repl !! stopC) 0 0 > val cb 0 0 = go (stopC + 1)
                | otherwise = stopC
           in go (bi + l + 1)

        unshiftTail repl bi l stopC lvl delta rLim = do
          unshifted <- mapM (\t -> shiftBelow (repl !! t) lvl (- delta) rLim) [bi + l .. stopC - 1]
          Right $ take bi repl ++ unshifted ++ drop stopC repl

uncollapseCols :: [MultiCol] -> Int -> Int -> Int -> Int -> Int -> Bool -> Either Err (Int, Parents)
uncollapseCols cols0 yIdx s stop b kb isFinStage = do
  parents0 <- toParents (take stop cols0)
  go cols0 parents0 (s + 1) stop
  where
    rChk = if b == 0 && kb == 0 then 1 else kb
    go cols parents pos stop
      | pos >= stop = Right (stop, parents)
      | otherwise =
          let c = cols !! pos
           in if val c 0 0 <= val (cols !! (pos - 1)) 0 0
                then go cols parents (pos + 1) stop
                else
                  let trig = findTrig cols parents c pos
                   in case trig of
                        Nothing -> go cols parents (pos + 1) stop
                        Just trig' ->
                          let shiftLvl =
                                let goL sl
                                      | sl < trig' && tail_ c sl > tail_ (cols !! (pos - 1)) sl = goL (sl + 1)
                                      | otherwise = sl
                                 in goL 0
                              shiftR
                                | shiftLvl == trig' && trig' == b && kb > 0 =
                                    let goR sr
                                          | sr < kb && val c b sr > val (cols !! (pos - 1)) b sr = goR (sr + 1)
                                          | otherwise = sr
                                     in goR 0
                                | otherwise = 0
                              delta = val (cols !! (pos - 1)) 0 0 + 1 - val (cols !! yIdx) 0 0
                           in do
                             ins <- mapM (\t -> shiftBelow (cols !! t) shiftLvl delta shiftR) [yIdx .. pos - 1]
                             tailSh <- mapM (\t -> shiftBelow (cols !! t) shiftLvl delta shiftR) [pos .. stop - 1]
                             let cols' = take pos cols ++ ins ++ tailSh ++ drop stop cols
                                 stop' = stop + length ins
                             parents' <- toParents (take stop' cols')
                             go cols' parents' (pos + length ins + 1) stop'

    findTrig cols parents c pos =
      let blkTrig =
            firstJust
              (\blk ->
                if blk < length c && length c <= b + 1
                  then
                    let (_, wpL) = parenAt parents pos blk
                     in if wpL == Just yIdx
                          && (length (fst (c !! blk)) > length (fst (cols !! yIdx !! blk)) || snd (c !! blk) > 0)
                        then Just blk
                        else Nothing
                  else Nothing)
              [0 .. b - 1]
       in case blkTrig of
            Just t -> Just t
            Nothing
              | length c == b + 1 ->
                  let (fpB, wpB) = parenAt parents pos b
                   in if isFinStage
                        then
                          if kb < length fpB && fpB !! kb == yIdx && length (fst (c !! b)) == kb + 1 && snd (c !! b) == 0
                            then Just b
                            else Nothing
                        else
                          let pRChk = if rChk < length fpB then Just (fpB !! rChk) else wpB
                           in if pRChk == Just yIdx && (length (fst (c !! b)) > rChk || snd (c !! b) > 0)
                                then Just b
                                else Nothing
              | otherwise -> Nothing

firstJust :: (a -> Maybe b) -> [a] -> Maybe b
firstJust _ [] = Nothing
firstJust f (x : xs) = case f x of
  Just y -> Just y
  Nothing -> firstJust f xs

-- 关联表：t_sh 键 (列, 块)，f_sh 键 (列, 块, 行)。
type TMap = [((Int, Int), Bool)]
type FMap = [((Int, Int, Int), Bool)]

tLookup :: TMap -> Int -> Int -> Bool
tLookup m t blk = fromMaybe False (lookup (t, blk) m)

fLookup :: FMap -> Int -> Int -> Int -> Bool
fLookup m t blk r = fromMaybe False (lookup (t, blk, r) m)

extendThresh :: [MultiCol] -> Int -> MultiCol -> Int
extendThresh cols stop thresh
  | stop < length cols && cmpMc (cols !! stop) thresh >= EQ = extendThresh cols (stop + 1) thresh
  | otherwise = stop

expandFinBlock :: [MultiCol] -> Int -> Either Err [MultiCol]
expandFinBlock matrix b = go matrix 0
  where
    go cols j
      | j >= length cols = Right cols
      | otherwise =
          let x = cols !! j
           in if length x > b + 1 || tail_ x b /= 0
                then go cols (j + 1)
                else
                  let vbX = fst (blkAt x b)
                      m = length vbX
                      blksY =
                        [ (map (+ 1) vi, ti + 1)
                        | i <- [0 .. b - 1]
                        , let (vi, ti) = blkAt x i
                        ]
                      blksY' = blksY ++ [(map (+ 1) vbX ++ [1], 0)]
                      yU = norm blksY'
                      threshU = norm (init blksY' ++ [(map (+ 1) vbX ++ [1, 1], 0)])
                      qual c =
                        cmpMc c threshU >= EQ
                          && not (b < length c && snd (c !! b) > 0 && length (fst (c !! b)) <= m)
                      reaches c =
                        b < length c && (length (fst (c !! b)) >= m + 2 || snd (c !! b) > 0)
                   in if j + 1 < length cols && qual (cols !! (j + 1))
                        then do
                          let end = extendQual cols (j + 2) qual
                          parents <- toParents (take end cols)
                          repl <- buildRepl cols j end parents x reaches yU m b
                          repl' <- tryCollapseRepl repl yU b m True
                          let lhs = repl' ++ [norm [([val yU 0 0 + 1], 0)]]
                              cols' =
                                if seqCmp lhs (drop end cols) == GT
                                  then take (j + 1) cols ++ repl' ++ drop end cols
                                  else take (j + 1) cols ++ drop end cols
                          go cols' (j + 1)
                        else go cols (j + 1)

    extendQual cols end qual
      | end < length cols && qual (cols !! end) = extendQual cols (end + 1) qual
      | otherwise = end

    buildRepl cols j end parents x reaches yU m b = loop (j + 1) [yU] [] []
      where
        loop t repl tSh fSh
          | t >= end = Right (reverse repl)
          | otherwise = do
              let reachesC = reaches (cols !! t)
              (newBlks, tSh', fSh') <- rewriteCol cols j t parents x reachesC m b tSh fSh
              loop (t + 1) (norm newBlks : repl) tSh' fSh'

    rewriteCol cols j t parents x reachesC m b tSh fSh = do
      let c = cols !! t
          step (acc, tShAcc, fShAcc) (blk, (vc, tc)) =
            let (fp, wp) = parenAt parents t blk
             in if blk > b
                  then Right (acc ++ [(vc, tc)], tShAcc, fShAcc)
                  else do
                    (nv, fSh1) <- foldM (row blk vc fp fShAcc tShAcc) ([], fShAcc) [0 .. length vc - 1]
                    let tIsSh = case wp of
                          Just w
                            | w > j ->
                                if tail_ (cols !! w) blk > 0 then tLookup tShAcc w blk else False
                            | w == j -> if blk < b && reachesC then True else False
                          _ -> False
                        tSh1 = ((t, blk), tIsSh) : tShAcc
                    Right (acc ++ [(nv, tc + (if tIsSh then 1 else 0))], tSh1, fSh1)
          row blk vc fp fShAcc tShAcc (nvAcc, fAcc) r =
            let pr = fp !! r
                sh =
                  if pr > j
                    then
                      if blk < length (cols !! pr) && r < length (fst (cols !! pr !! blk))
                        then fLookup fAcc pr blk r
                        else tLookup tShAcc pr blk
                    else
                      if pr == j
                        then
                          if blk < b
                            then (blk < length x && r < length (fst (x !! blk))) || reachesC
                            else tLookup tShAcc t (b - 1) && (r < m || (r == m && reachesC))
                        else False
             in Right (nvAcc ++ [vc !! r + (if sh then 1 else 0)], ((t, blk, r), sh) : fAcc)
      (newBlks, tSh', fSh') <- foldM step ([], tSh, fSh) (zip [0 ..] c)
      Right (newBlks, tSh', fSh')

undoExpandFinBlock :: [MultiCol] -> Int -> Either Err [MultiCol]
undoExpandFinBlock matrix b = go matrix (length matrix - 1)
  where
    go cols j
      | j < 0 = Right cols
      | otherwise =
          let x = cols !! j
           in if length x > b + 1 || tail_ x b /= 0
                then go cols (j - 1)
                else
                  let vbX = fst (blkAt x b)
                      m = length vbX
                      (blksY, blksZ) =
                        unzip
                          [ ( (map (+ 1) vi, ti + 1)
                            , (map (+ 2) vi, ti + 2) )
                          | i <- [0 .. b - 1]
                          , let (vi, ti) = blkAt x i
                          ]
                      blksY' = blksY ++ [(map (+ 1) vbX ++ [1], 0)]
                      blksZ' = blksZ ++ [(map (+ 2) vbX ++ [2, 1], 0)]
                      yU = norm blksY'
                      zU = norm blksZ'
                      yIdx = j + 1
                   in if yIdx >= length cols || not (eqMc (cols !! yIdx) yU)
                        then go cols (j - 1)
                        else
                          let s = yIdx + 1
                           in if s >= length cols || cmpMc (cols !! s) zU == LT
                                then go cols (j - 1)
                                else
                                  let stop0 = extendThresh cols s zU
                                   in do
                                     (stop, parents) <- uncollapseCols cols yIdx s stop0 b m True
                                     repl <-
                                       undoRows cols yIdx s stop parents x b m
                                         (\c -> b < length c && (length (fst (c !! b)) >= m + 2 || snd (c !! b) > 0))
                                         FinMode
                                     let z0 = norm [([val yU 0 0 + 1], 0)]
                                         keep = stop < length cols && cmpMc (cols !! stop) z0 >= EQ
                                         cols' =
                                           if keep
                                             then take yIdx cols ++ repl ++ drop yIdx cols
                                             else take yIdx cols ++ repl ++ drop stop cols
                                     go cols' (j - 1)

data UndoMode = FinMode | WMode deriving (Eq)

undoRows ::
  [MultiCol]
  -> Int
  -> Int
  -> Int
  -> Parents
  -> MultiCol
  -> Int
  -> Int
  -> (MultiCol -> Bool)
  -> UndoMode
  -> Either Err [MultiCol]
undoRows cols yIdx s stop parents x b kb reaches mode = loop s [] [] []
  where
    loop pos repl tSh fSh
      | pos >= stop = Right (reverse repl)
      | otherwise = do
          let c = cols !! pos
              reachesC = reaches c
              step (acc, tShAcc, fShAcc) (blk, (vc, tc)) =
                let (fp, wp) = parenAt parents pos blk
                 in if blk > b
                      then Right (acc ++ [(vc, tc)], tShAcc, fShAcc)
                      else do
                        (nv, fSh1) <- foldM (row blk vc fp fShAcc tShAcc) ([], fShAcc) [0 .. length vc - 1]
                        let tIsSh = case wp of
                              Just w
                                | w > yIdx ->
                                    if tail_ (cols !! w) blk > 0 then tLookup tShAcc w blk else False
                                | w == yIdx ->
                                    if mode == WMode then reachesC else blk < b && reachesC
                              _ -> False
                            tSh1 = ((pos, blk), tIsSh) : tShAcc
                        Right (acc ++ [(nv, tc - (if tIsSh then 1 else 0))], tSh1, fSh1)
              row blk vc fp fShAcc tShAcc (nvAcc, fAcc) r =
                let pr = fp !! r
                    sh =
                      if pr > yIdx
                        then
                          if blk < length (cols !! pr) && r < length (fst (cols !! pr !! blk))
                            then fLookup fAcc pr blk r
                            else tLookup tShAcc pr blk
                        else
                          if pr == yIdx
                            then
                              if blk < b
                                then (blk < length x && r < length (fst (x !! blk))) || reachesC
                                else
                                  if mode == WMode
                                    then (b == 0 || tLookup tShAcc pos (b - 1))
                                      && (r < kb || (r == 0 && kb == 0 && b == 0))
                                    else tLookup tShAcc pos (b - 1) && (r < kb || (r == kb && reachesC))
                            else False
                 in Right (nvAcc ++ [vc !! r - (if sh then 1 else 0)], ((pos, blk, r), sh) : fAcc)
          (newBlks, tSh', fSh') <- foldM step ([], tSh, fSh) (zip [0 ..] c)
          loop (pos + 1) (norm newBlks : repl) tSh' fSh'

expandWBlock :: [MultiCol] -> Int -> Either Err [MultiCol]
expandWBlock matrix b = go matrix 0
  where
    go cols j
      | j >= length cols = Right cols
      | otherwise =
          let x = cols !! j
           in if length x > b + 1 || tail_ x b /= 0
                then go cols (j + 1)
                else
                  let blksXw =
                        [ (map (+ 1) vi, ti + 1)
                        | i <- [0 .. b - 1]
                        , let (vi, ti) = blkAt x i
                        ]
                      vbX = fst (blkAt x b)
                      kb = length vbX
                      blksXw' = blksXw ++ [(map (+ 1) vbX, 1)]
                      xW = norm blksXw'
                      thresh = norm (blksXw' ++ [([1], 0)])
                   in if j + 1 < length cols && cmpMc (cols !! (j + 1)) thresh >= EQ
                        then do
                          let end = extendThresh cols (j + 2) thresh
                          parents <- toParents (take end cols)
                          repl <- buildRepl cols j end parents x xW kb b
                          repl' <- tryCollapseRepl repl xW b kb False
                          let lhs = repl' ++ [norm [([val xW 0 0 + 1], 0)]]
                              cols' =
                                if seqCmp lhs (drop end cols) == GT
                                  then take (j + 1) cols ++ repl' ++ drop end cols
                                  else take (j + 1) cols ++ drop end cols
                          go cols' (j + 1)
                        else go cols (j + 1)

    buildRepl cols j end parents x xW kb b = loop (j + 1) [xW] [] []
      where
        loop t repl tSh fSh
          | t >= end = Right (reverse repl)
          | otherwise = do
              (newBlks, tSh', fSh') <- rewriteCol cols j t parents x kb b tSh fSh
              loop (t + 1) (norm newBlks : repl) tSh' fSh'

    rewriteCol cols j t parents x kb b tSh fSh = do
      let c = cols !! t
          reachesC = length c > b + 1
          step (acc, tShAcc, fShAcc) (blk, (vc, tc)) =
            let (fp, wp) = parenAt parents t blk
             in if blk > b
                  then Right (acc ++ [(vc, tc)], tShAcc, fShAcc)
                  else do
                    (nv, fSh1) <- foldM (row blk vc fp fShAcc tShAcc) ([], fShAcc) [0 .. length vc - 1]
                    let tIsSh = case wp of
                          Just w
                            | w > j ->
                                if tail_ (cols !! w) blk > 0 then tLookup tShAcc w blk else False
                            | w == j -> reachesC
                          _ -> False
                        tSh1 = ((t, blk), tIsSh) : tShAcc
                    Right (acc ++ [(nv, tc + (if tIsSh then 1 else 0))], tSh1, fSh1)
          row blk vc fp fShAcc tShAcc (nvAcc, fAcc) r =
            let pr = fp !! r
                sh =
                  if pr > j
                    then
                      if blk < length (cols !! pr) && r < length (fst (cols !! pr !! blk))
                        then fLookup fAcc pr blk r
                        else tLookup tShAcc pr blk
                    else
                      if pr == j
                        then
                          if blk < b
                            then (blk < length x && r < length (fst (x !! blk))) || reachesC
                            else (b == 0 || tLookup tShAcc t (b - 1))
                              && (r < kb || (r == 0 && kb == 0 && b == 0))
                        else False
             in Right (nvAcc ++ [vc !! r + (if sh then 1 else 0)], ((t, blk, r), sh) : fAcc)
      (newBlks, tSh', fSh') <- foldM step ([], tSh, fSh) (zip [0 ..] c)
      Right (newBlks, tSh', fSh')

undoExpandWBlock :: [MultiCol] -> Int -> Either Err [MultiCol]
undoExpandWBlock matrix b = go matrix (length matrix - 1)
  where
    go cols j
      | j < 0 = Right cols
      | otherwise =
          let x = cols !! j
           in if length x > b + 1 || tail_ x b /= 0
                then go cols (j - 1)
                else
                  let (blksXw, blksZw) =
                        unzip
                          [ ( (map (+ 1) vi, ti + 1)
                            , (map (+ 2) vi, ti + 2) )
                          | i <- [0 .. b - 1]
                          , let (vi, ti) = blkAt x i
                          ]
                      vbX = fst (blkAt x b)
                      kb = length vbX
                      blksXw' = blksXw ++ [(map (+ 1) vbX, 1)]
                      blksZw' = blksZw ++ [(map (+ 2) vbX, 2)]
                      xW = norm blksXw'
                      zW1 = norm (blksZw' ++ [([1], 0)])
                      yIdx = j + 1
                   in if yIdx >= length cols || not (eqMc (cols !! yIdx) xW)
                        then go cols (j - 1)
                        else
                          let s = yIdx + 1
                           in if s >= length cols || cmpMc (cols !! s) zW1 == LT
                                then go cols (j - 1)
                                else
                                  let stop0 = extendThresh cols s zW1
                                   in do
                                     (stop, parents) <- uncollapseCols cols yIdx s stop0 b kb False
                                     repl <-
                                       undoRows cols yIdx s stop parents x b kb
                                         (\c -> length c > b + 1)
                                         WMode
                                     let z0 = norm [([val xW 0 0 + 1], 0)]
                                         keep = stop < length cols && cmpMc (cols !! stop) z0 >= EQ
                                         cols' =
                                           if keep
                                             then take yIdx cols ++ repl ++ drop yIdx cols
                                             else take yIdx cols ++ repl ++ drop stop cols
                                     go cols' (j - 1)

-- 普通列 <-> 三角列

expandAt :: [MultiCol] -> Int -> Int -> MultiCol -> Int -> Either Err ([MultiCol], Bool)
expandAt cols j k1 y end = do
  parents <- toParents (take end cols)
  let masks = ancMasks0 parents j end k1
  repl <- foldM (add parents masks) [y] [j + 1 .. end - 1]
  let lhs = repl ++ [norm [([val y 0 0 + 1], 0)]]
  Right (repl, seqCmp lhs (drop end cols) == GT)
  where
    add parents masks repl t =
      let rawLevel = bitLen (masks !! (t - j - 1)) - 1
          cur = cols !! t
          level =
            if t == end - 1
              && length cur == 1
              && snd (cur !! 0) == 0
              && length (fst (cur !! 0)) <= rawLevel
              then
                let (fp0, wp0) = parenAt parents t 0
                    direct =
                      if rawLevel == 0
                        then Just (t - 1)
                        else
                          if rawLevel - 1 < length fp0
                            then Just (fp0 !! (rawLevel - 1))
                            else wp0
                 in if direct == Just j then rawLevel - 1 else rawLevel
              else rawLevel
       in inc0 cur level >>= \c -> Right (repl ++ [c])

undoTail :: [MultiCol] -> Int -> Int -> Int -> Int -> Int -> Either Err ([MultiCol], Int, Bool)
undoTail cols j k yIdx s stop = do
  z <- inc0 (cols !! j) (k + 1) >>= \c -> inc0 c (k + 2)
  parents <- toParents (take stop cols)
  let masks = ancMasks0 parents yIdx stop (k + 1)
  walk parents masks z s [] (s, cols !! s, 0, False)
  where
    walk parents masks z pos repl last@(lastPos, lastC, lastLevel, lastStopped)
      | pos >= stop = finish parents masks z repl last
      | otherwise =
          let c = cols !! pos
              level = bitLen (masks !! (pos - yIdx - 1)) - 1
              (fp0, wp0) = parenAt parents pos 0
              pAtLvl =
                if level < length fp0
                  then Just (fp0 !! level)
                  else if snd (c !! 0) > 0 then wp0 else Nothing
              stopped = level <= k && pAtLvl == Just j
           in do
              c' <- dec0 c level (if stopped then Just (level + 1) else Nothing)
              let last' = (pos, c, level, stopped)
              if stopped
                then finish parents masks z (repl ++ [c']) last'
                else walk parents masks z (pos + 1) (repl ++ [c']) last'
    finish parents masks z repl (lastPos, lastC, lastLevel, lastStopped) =
      let end = lastPos + 1
          zVal = val z 0 0
          keep1 = end < length cols && cmpMc (cols !! end) (norm [([zVal], 0)]) >= EQ
          keep2 =
            if length lastC == 1
              && snd (lastC !! 0) == 0
              && length (fst (lastC !! 0)) <= lastLevel
              then
                let (fp0, wp0) = parenAt parents lastPos 0
                    direct =
                      if lastLevel == 0
                        then Just (lastPos - 1)
                        else
                          if lastLevel - 1 < length fp0
                            then Just (fp0 !! (lastLevel - 1))
                            else wp0
                 in direct == Just yIdx
              else False
          keep3 =
            lastStopped
              && ( length lastC > 1
                  || snd (lastC !! 0) > 0
                  || length (fst (lastC !! 0)) > lastLevel + 1
                 )
          keep = keep1 || keep2 || keep3
       in Right (repl, end, keep)

ordToTriStage3 :: [MultiCol] -> Either Err [MultiCol]
ordToTriStage3 matrix = go matrix 0
  where
    go cols j
      | j >= length cols = Right cols
      | otherwise =
          let x = cols !! j
              v0 = fst (x !! 0)
              t0 = snd (x !! 0)
           in if length x == 1 && t0 == 1
                then
                  if length v0 >= 1
                    then do
                      let threshW = norm [([val x 0 0 + 1, val x 0 1 + 1], 0)]
                      if j + 1 < length cols && cmpMc (cols !! (j + 1)) threshW >= EQ
                        then do
                          let end = extendThresh cols (j + 2) threshW
                          parentsCur <- toParents (take (j + 1) cols)
                          let wp = snd (parenAt parentsCur j 0)
                          case wp of
                            Nothing -> Left ErrParse
                            Just wpIdx -> do
                              let cWp = cols !! wpIdx
                              headWp <- inc0 cWp (length (fst (cWp !! 0)) + 1) >>= \c -> inc0 c 1
                              repl <- mapM (\t -> inc0 (cols !! t) 1) [j + 1 .. end - 1]
                              let repl' = headWp : repl
                                  lhs = repl' ++ [norm [([val headWp 0 0 + 1], 0)]]
                                  cols' =
                                    if seqCmp lhs (drop end cols) == GT
                                      then take (j + 1) cols ++ repl' ++ drop end cols
                                      else take (j + 1) cols ++ drop end cols
                              go cols' (j + 1)
                        else go cols (j + 1)
                    else go cols (j + 1)
                else
                  if length x > 1 || t0 > 1
                    then Left ErrRange
                    else do
                      let k = length v0
                          k1 = k + 1
                      y <- inc0 x k1
                      headC <- inc0 y 1
                      let xW = norm [(map (+ 1) v0, 1)]
                          threshold = norm [(fst (y !! 0) ++ [1], 0)]
                      stageNormal cols j k k1 y headC xW threshold

    -- 非 tail==1 的普通列主流程。
    stageNormal cols j k k1 y headC xW threshold
      | j + 1 >= length cols || not (eqMc (cols !! (j + 1)) xW) = do
          let s = j + 1
          cols' <-
            if s < length cols && cmpMc (cols !! s) threshold >= EQ
              then do
                let end = extendThresh cols s threshold
                (repl, keepRepl) <- expandAt cols j k1 y end
                Right $
                  if keepRepl
                    then take s cols ++ repl ++ drop end cols
                    else take s cols ++ drop end cols
              else Right cols
          go cols' (j + 1)
      | k == 0 = do
          let (s, overtall) =
                if j + 2 < length cols && eqMc (cols !! (j + 2)) headC
                  then (j + 3, False)
                  else
                    if j + 2 < length cols
                      && (snd (cols !! (j + 2) !! 0) > 0 || length (fst (cols !! (j + 2) !! 0)) > 1)
                      && val (cols !! (j + 2)) 0 0 == 2
                        then (j + 2, True)
                        else
                          let m = countXW cols (j + 1) xW
                          in (j + 1 + m, False)
          cols' <-
            if s < length cols && (overtall || cmpMc (cols !! s) threshold >= EQ)
              then do
                let end = extendThresh cols s threshold
                (repl, keepRepl) <- expandAt cols j k1 y end
                let slice =
                      if overtall
                        then (if keepRepl then headC : repl else [headC])
                        else if keepRepl then repl else []
                Right $ take s cols ++ slice ++ drop end cols
              else Right cols
          go cols' (j + 1)
      | otherwise = do
          let endW = extendThresh cols (j + 1) xW
          if endW == j + 2
            then do
              let end = extendThresh cols endW threshold
              cols' <-
                if end > endW
                  then do
                    (repl, keepRepl) <- expandAt cols j k1 y end
                    Right $
                      if keepRepl
                        then take endW cols ++ repl ++ drop end cols
                        else take endW cols ++ drop end cols
                  else Right cols
              go cols' (j + 1)
            else do
              parentsW <- toParents (take endW cols)
              let isDirect idx =
                    let ci = cols !! idx
                    in length ci == 1
                      && snd (ci !! 0) > 0
                      && length (fst (ci !! 0)) == k
                      && cmpMc ci xW == GT
                      && rowKAncIs0 parentsW idx k j
                  isWPlus idx =
                    let ci = cols !! idx
                    in length ci > 1
                      && snd (ci !! 0) > 0
                      && length (fst (ci !! 0)) == k
                      && rowKAncIs0 parentsW idx k j
                  xwBound = norm [([fst (xW !! 0) !! 0 + 1], 0)]
                  foldRuns subStart subStop ctxStop =
                    let goF i out changed
                          | i >= subStop = (reverse out, changed)
                          | isDirect i =
                              let (i', out1) = foldDirect i out
                              in goF i' out1 True
                          | isWPlus i = goF (i + 1) (truncAndUnpack (cols !! i) k1 : out) True
                          | otherwise = goF (i + 1) (cols !! i : out) changed
                        foldDirect i out
                          | i < subStop && isDirect i =
                              foldDirect (i + 1) (truncAndUnpack (cols !! i) k1 : out)
                          | otherwise =
                              let out' =
                                    if i >= ctxStop || cmpMc (cols !! i) xW == LT
                                      then xW : out
                                      else
                                        if eqMc (cols !! i) xW
                                          && (i + 1 >= ctxStop || cmpMc (cols !! (i + 1)) xwBound == LT)
                                            then xW : out
                                            else out
                               in (i, out')
                    in goF subStart [] False
                  finIdx =
                    firstJust
                      (\scan ->
                        if length (fst (cols !! scan !! 0)) >= k1
                          && rowKAncIs0 parentsW scan k j
                          then Just scan
                          else Nothing)
                      [j + 2 .. endW - 1]
              case finIdx of
                Nothing -> do
                  let end = extendThresh cols endW threshold
                  cols' <-
                    if end > endW
                      then do
                        (repl, keepRepl) <- expandAt cols j k1 y end
                        let (truncSh, _) = foldRuns (j + 2) endW endW
                        Right $
                          if keepRepl
                            then take (j + 2) cols ++ truncSh ++ repl ++ drop end cols
                            else take (j + 2) cols ++ truncSh ++ drop end cols
                      else do
                        let (truncSh, changed) = foldRuns (j + 2) endW endW
                        Right $
                          if changed
                            then take (j + 2) cols ++ truncSh ++ drop endW cols
                            else cols
                  go cols' (j + 1)
                Just finIdx -> do
                  let cFin = cols !! finIdx
                  if length cFin == 1 && snd (cFin !! 0) == 0 && length (fst (cFin !! 0)) == k1
                    then do
                      let s = finIdx + 1
                          (foldedPre, changed) = foldRuns (j + 2) finIdx endW
                          truncSh = foldedPre ++ [cFin]
                      cols' <-
                        if s < length cols && cmpMc (cols !! s) threshold >= EQ
                          then do
                            let end = extendThresh cols s threshold
                            (repl, keepRepl) <- expandAt cols j k1 y end
                            Right $
                              take (j + 2) cols
                                ++ (if keepRepl then truncSh ++ repl else truncSh)
                                ++ drop end cols
                          else
                            if changed
                              then Right $ take (j + 2) cols ++ foldedPre ++ drop finIdx cols
                              else Right cols
                      go cols' (j + 1)
                    else do
                      let end = extendThresh cols (finIdx + 1) threshold
                      (repl, keepRepl) <- expandAt cols j k1 y end
                      let (foldedPre, _) = foldRuns (j + 2) finIdx endW
                          truncSh = foldedPre ++ [truncOnly cFin k1]
                          cols' =
                            take (j + 2) cols
                              ++ (if keepRepl then truncSh ++ repl else truncSh)
                              ++ drop end cols
                      go cols' (j + 1)

countXW :: [MultiCol] -> Int -> MultiCol -> Int
countXW cols start xW = go 0
  where
    go m
      | start + m < length cols && eqMc (cols !! (start + m)) xW = go (m + 1)
      | otherwise = m

isInActiveWSpan :: [MultiCol] -> Int -> Either Err Bool
isInActiveWSpan cols j
  | j + 1 >= length cols = Right False
  | otherwise = scan (j - 1) Nothing
  where
    scan jw pAll
      | jw < 0 = Right False
      | otherwise =
          let cw = cols !! jw
           in if length cw == 1 && snd (cw !! 0) == 1 && length (fst (cw !! 0)) >= 1
                then
                  let zW = norm [([val cw 0 0 + 2, val cw 0 1 + 1], 0)]
                   in if jw + 2 < length cols && cmpMc (cols !! (jw + 2)) zW >= EQ
                        && all (\t -> cmpMc (cols !! t) zW >= EQ) [jw + 2 .. j]
                        then do
                          pAll' <- case pAll of
                            Just pa -> Right pa
                            Nothing -> toParents (take (j + 2) cols)
                          let wp = snd (parenAt pAll' jw 0)
                          case wp of
                            Nothing -> scan (jw - 1) (Just pAll')
                            Just wpIdx -> do
                              let cWp = cols !! wpIdx
                                  kWp = length (fst (cWp !! 0))
                              headWp <- inc0 cWp (kWp + 1) >>= \c -> inc0 c 1
                              if eqMc (cols !! (jw + 1)) headWp
                                then
                                  let cY = cols !! (j + 1)
                                   in if length (fst (cY !! 0)) > kWp + 1
                                        && rowKAncIs0 pAll' (j + 1) kWp wpIdx
                                        then Right True
                                        else scan (jw - 1) (Just pAll')
                                else scan (jw - 1) (Just pAll')
                        else scan (jw - 1) pAll
                else scan (jw - 1) pAll

triToOrdStage3 :: [MultiCol] -> Either Err [MultiCol]
triToOrdStage3 matrix = go matrix (length matrix - 1)
  where
    go cols j
      | j < 0 = Right cols
      | otherwise =
          let x = cols !! j
              v0 = fst (x !! 0)
              t0 = snd (x !! 0)
           in if length x == 1 && t0 == 1
                then branchTail1 cols j >>= \cols' -> go cols' (j - 1)
                else
                  if length x > 1 || t0 > 1
                    then go cols (j - 1)
                    else branchNormal cols j

    branchTail1 cols j =
      let x = cols !! j
          v0 = fst (x !! 0)
       in if length v0 >= 1
            then do
              let zW = norm [([val x 0 0 + 2, val x 0 1 + 1], 0)]
              if j + 2 < length cols && cmpMc (cols !! (j + 2)) zW >= EQ
                then do
                  parentsCur <- toParents (take (j + 1) cols)
                  let wp = snd (parenAt parentsCur j 0)
                  case wp of
                    Nothing -> Right cols
                    Just wpIdx -> do
                      let cWp = cols !! wpIdx
                      headWp <- inc0 cWp (length (fst (cWp !! 0)) + 1) >>= \c -> inc0 c 1
                      if eqMc (cols !! (j + 1)) headWp
                        then do
                          let stop = extendThresh cols (j + 3) zW
                          replUndo <- mapM (\pos -> dec0 (cols !! pos) 1 Nothing) [j + 2 .. stop - 1]
                          let keep =
                                stop < length cols
                                  && cmpMc (cols !! stop) (norm [([val headWp 0 0 + 1], 0)]) >= EQ
                              cols' =
                                if keep
                                  then take (j + 1) cols ++ replUndo ++ drop (j + 1) cols
                                  else take (j + 1) cols ++ replUndo ++ drop stop cols
                          Right cols'
                        else Right cols
                else Right cols
            else Right cols

    branchNormal cols j = do
      let x = cols !! j
          v0 = fst (x !! 0)
          k = length v0
          k1 = k + 1
      y <- inc0 x k1
      headC <- inc0 y 1
      let xW = norm [(map (+ 1) v0, 1)]
          yW = norm [(map (+ 1) (fst (y !! 0)), 1)]
      z <- inc0 y (k + 2)
      if j + 1 >= length cols || not (eqMc (cols !! (j + 1)) xW)
        then do
          active <- isInActiveWSpan cols j
          if active
            then go cols (j - 1)
            else
              let yIdx = j + 1
               in if yIdx >= length cols || not (eqMc (cols !! yIdx) y)
                    then go cols (j - 1)
                    else
                      let s = yIdx + 1
                       in if s >= length cols || cmpMc (cols !! s) z == LT
                            then go cols (j - 1)
                            else do
                              let stop = extendThresh cols s z
                              (repl, end, keep) <- undoTail cols j k yIdx s stop
                              let cols' =
                                    if keep
                                      then take yIdx cols ++ repl ++ drop yIdx cols
                                      else take yIdx cols ++ repl ++ drop end cols
                              go cols' (j - 1)
        else
          if k == 0
            then branchK0 cols j k k1 y headC xW yW z
            else branchKPos cols j k k1 y headC xW yW z

    branchK0 cols j k k1 y headC xW yW z = do
      (yIdx, s) <-
        if j + 2 < length cols && eqMc (cols !! (j + 2)) headC
          then do
            let yIdx = j + 3
            if yIdx >= length cols || not (eqMc (cols !! yIdx) y)
              then Right (-1, -1)
              else
                if yIdx + 2 >= length cols || not (eqMc (cols !! (yIdx + 1)) yW)
                  then Right (-1, -1)
                  else do
                    shiftedHead <- inc0 headC 1
                    let cAfter = cols !! (yIdx + 2)
                    if (snd (cAfter !! 0) > 0 || length (fst (cAfter !! 0)) > 1)
                      && val cAfter 0 0 == 3
                      then Right (yIdx, yIdx + 2)
                      else
                        if not (eqMc cAfter shiftedHead)
                          then Right (-1, -1)
                          else Right (yIdx, yIdx + 3)
          else
            let m = countXW cols (j + 1) xW
                yIdx = j + 1 + m
             in if yIdx >= length cols || not (eqMc (cols !! yIdx) y)
                  then Right (-1, -1)
                  else
                    let m2 = countEq cols (yIdx + 1) yW
                    in if m2 /= m
                         then Right (-1, -1)
                         else Right (yIdx, yIdx + 1 + m)
      if yIdx < 0
        then go cols (j - 1)
        else
          let s = s
           in if s >= length cols || cmpMc (cols !! s) z == LT
                then go cols (j - 1)
                else do
                  let stop = extendThresh cols s z
                  (repl, end, keep) <- undoTail cols j k yIdx s stop
                  let cols' =
                        if keep
                          then take yIdx cols ++ repl ++ drop yIdx cols
                          else take yIdx cols ++ repl ++ drop end cols
                  go cols' (j - 1)

    branchKPos cols j k k1 y headC xW yW z = do
      let endW = extendThresh cols (j + 1) xW
          xwBound = norm [([fst (xW !! 0) !! 0 + 1], 0)]
      pW <- toParents (take endW cols)
      let unfold subStart subStop allowFinal mCtxStop pSub =
            unfoldWRuns cols j k k1 xW xwBound subStart subStop allowFinal mCtxStop pSub pW
      res <- matchY cols j k k1 y xW yW z endW pW unfold
      case res of
        Just cols' -> go cols' (j - 1)
        Nothing -> do
          restored <- unfold (j + 2) endW True Nothing Nothing
          let slice = take (endW - (j + 2)) (drop (j + 2) cols)
              cols' =
                if restored /= slice
                  then take (j + 2) cols ++ restored ++ drop endW cols
                  else cols
          go cols' (j - 1)

    matchY cols j k k1 y xW yW z yIdx pW unfold =
      if not (yIdx < length cols && eqMc (cols !! yIdx) y && yIdx + 1 < length cols && eqMc (cols !! (yIdx + 1)) yW)
        then Right Nothing
        else do
      let firstOk =
            if yIdx > j + 2
              then
                let cLast = cols !! (yIdx - 1)
                in length cLast == 1
                  && snd (cLast !! 0) == 0
                  && length (fst (cLast !! 0)) == k1
                  && fst (cLast !! 0) !! k >= 1
                  && rowKAncIs0 pW (yIdx - 1) k j
              else False
      if firstOk
        then do
          unfoldedPre <- unfold (j + 2) (yIdx - 1) False (Just yIdx) (Just pW)
          let tmpSh = xW : unfoldedPre
              mP = length tmpSh
          if yIdx + 1 + mP < length cols
            then do
              let tmp = take (j + 1) cols ++ tmpSh
              pTmp <- toParents tmp
              let mTmp = ancMasks0 pTmp j (length tmp) k1
              expSh <- mapM (\t -> inc0 (tmp !! t) (bitLen (mTmp !! (t - j - 1)) - 1)) [j + 1 .. length tmp - 1]
              let cOv = cols !! (yIdx + 1 + mP)
              shiftedH <- inc0 (cols !! (yIdx - 1)) k1
              if take mP (drop (yIdx + 1) cols) == expSh
                && ( length cOv > 1
                    || snd (cOv !! 0) > 0
                    || length (fst (cOv !! 0)) > k1
                   )
                && [val cOv 0 r | r <- [0 .. k1 - 1]] == fst (shiftedH !! 0)
                then do
                  let s = yIdx + 1 + mP
                      stop = extendThresh cols s z
                  (repl, end, keep) <- undoTail cols j k yIdx s stop
                  let cols' =
                        if keep
                          then take (j + 1) cols ++ tmpSh ++ repl ++ drop yIdx cols
                          else take (j + 1) cols ++ tmpSh ++ repl ++ drop end cols
                  Right (Just cols')
                else secondCand cols j k k1 y xW yW z yIdx pW unfold
            else secondCand cols j k k1 y xW yW z yIdx pW unfold
        else secondCand cols j k k1 y xW yW z yIdx pW unfold

    secondCand cols j k k1 y xW yW z yIdx pW unfold = do
      unfolded3 <- unfold (j + 2) yIdx False Nothing (Just pW)
      let cands0 = [xW : unfolded3]
      cands1 <-
        if yIdx > j + 2
          then
            let cLast = cols !! (yIdx - 1)
            in if length cLast == 1
                  && snd (cLast !! 0) == 0
                  && length (fst (cLast !! 0)) == k1
                  && fst (cLast !! 0) !! k >= 1
                  && rowKAncIs0 pW (yIdx - 1) k j
                then do
                  unfolded1 <- unfold (j + 2) (yIdx - 1) False (Just yIdx) (Just pW)
                  Right $ cands0 ++ [xW : unfolded1 ++ [cLast]]
                else Right cands0
          else Right cands0
      tryCands cands1
      where
        tryCands [] = Right Nothing
        tryCands (candSh : rest) = do
          let mC = length candSh
          if yIdx + mC >= length cols
            then tryCands rest
            else do
              let tmp = take (j + 1) cols ++ candSh
              pTmp <- toParents tmp
              let mTmp = ancMasks0 pTmp j (length tmp) k1
              expSh <- mapM (\t -> inc0 (tmp !! t) (bitLen (mTmp !! (t - j - 1)) - 1)) [j + 1 .. length tmp - 1]
              if take mC (drop (yIdx + 1) cols) == expSh
                then do
                  let s = yIdx + 1 + mC
                  if s < length cols && cmpMc (cols !! s) z >= EQ
                    then do
                      let stop = extendThresh cols s z
                      (repl, end, keep) <- undoTail cols j k yIdx s stop
                      let cols' =
                            if keep
                              then take (j + 1) cols ++ candSh ++ repl ++ drop yIdx cols
                              else take (j + 1) cols ++ candSh ++ repl ++ drop end cols
                      Right (Just cols')
                    else tryCands rest
                else tryCands rest

countEq :: [MultiCol] -> Int -> MultiCol -> Int
countEq cols start xW = go 0
  where
    go m
      | start + m < length cols && eqMc (cols !! (start + m)) xW = go (m + 1)
      | otherwise = m

unfoldWRuns ::
  [MultiCol]
  -> Int
  -> Int
  -> Int
  -> MultiCol
  -> MultiCol
  -> Int
  -> Int
  -> Bool
  -> Maybe Int
  -> Maybe Parents
  -> Parents
  -> Either Err [MultiCol]
unfoldWRuns cols j k k1 xW xwBound subStart subStop allowFinal mCtxStop pSub _pW = do
  let hasAny =
        any
          (\t ->
            let v0 = fst (cols !! t !! 0)
             in length v0 >= k1 && v0 !! k >= 1)
          [subStart .. subStop - 1]
  if not hasAny
    then Right (take (subStop - subStart) (drop subStart cols))
    else do
      let cStop = fromMaybe subStop mCtxStop
      pSub' <- case pSub of
        Just ps -> Right ps
        Nothing -> toParents (take cStop cols)
      loop pSub' cStop subStart []
  where
    loop :: Parents -> Int -> Int -> [MultiCol] -> Either Err [MultiCol]
    loop pSub' cStop i out
      | i >= subStop = Right (reverse out)
      | otherwise =
          let ci = cols !! i
              (v0i, t0i) = ci !! 0
           in if
                ( length v0i > k1
                  || (length v0i == k1 && (t0i > 0 || length ci > 1))
                )
                  && rowKAncIs0 pSub' i k j
                then
                  let newBlk =
                        norm
                          ([(take k v0i, v0i !! k), (drop k1 v0i, t0i)] ++ drop 1 ci)
                   in loop pSub' cStop (i + 1) (newBlk : out)
                else
                  let r0 = i
                      i' = advance pSub' i
                      unfoldOne t =
                        norm
                          [ ( take k (fst (cols !! t !! 0))
                            , fst (cols !! t !! 0) !! k
                            )
                          ]
                  in if i' > r0
                    then
                      let unfolded = map unfoldOne [r0 .. i' - 1]
                      in if i' < subStop && eqMc (cols !! i') xW
                           then
                             let out1 = reverse unfolded ++ out
                             in if i' + 1 >= cStop || cmpMc (cols !! (i' + 1)) xwBound == LT
                                  then loop pSub' cStop (i' + 1) out1
                                  else loop pSub' cStop i' out1
                           else if i' < cStop
                             then loop pSub' cStop i' (reverse unfolded ++ out)
                             else
                               if allowFinal && i' - r0 >= 2
                                 then
                                   let unfolded2 = map unfoldOne [r0 .. i' - 2]
                                       out1 = reverse unfolded2 ++ [cols !! (i' - 1)] ++ out
                                   in loop pSub' cStop i' out1
                                 else
                                   let kept = take (i' - r0) (drop r0 cols)
                                   in loop pSub' cStop i' (reverse kept ++ out)
                    else loop pSub' cStop (i' + 1) (cols !! i : out)
    advance pSub' i
      | i < subStop
          , let ci = cols !! i
          , length ci == 1
          , snd (ci !! 0) == 0
          , length (fst (ci !! 0)) == k1
          , fst (ci !! 0) !! k >= 1
          , rowKAncIs0 pSub' i k j =
          advance pSub' (i + 1)
      | otherwise = i

-- 桥接：BTBMS <-> MultiCol <-> ωMN

cmpBtExpr :: BtExpr -> BtExpr -> Ordering
cmpBtExpr a b = cmpList cmpCol a b
  where
    cmpCol c d = cmpList cmpEntry c d
    cmpEntry e f = cmpPair (compare (beParent e) (beParent f)) (cmpBtExpr (beHeight e) (beHeight f))

cmpMnExpr :: MnExpr -> MnExpr -> Ordering
cmpMnExpr a b = cmpList cmpCol a b
  where
    cmpCol c d = cmpList cmpEntry c d
    cmpEntry (p, s) (q, t) = cmpPair (compare p q) (compare s t)

eqLayers :: [MultiCol] -> [MultiCol] -> Bool
eqLayers a b = and (zipWith eqMc a b) && length a == length b

btToLayers :: BtExpr -> Either Err [MultiCol]
btToLayers bt = go [] 0
  where
    go layers j
      | j >= length bt = Right layers
      | otherwise = do
          (blks, _) <- entries layers j [([], 0)] (bt !! j)
          go (layers ++ [norm blks]) (j + 1)
    entries layers j blks col = case col of
      [] -> Right (blks, layers)
      e : rest ->
        let p = beParent e
            ht = beHeight e
            b = length blks - 1
        in if null ht
             then
               let r = length (fst (blks !! b))
                   v = 1 + val (layers !! fromIntegral p) b r
                   blks' = updateBlk blks b (fst (blks !! b) ++ [v]) (snd (blks !! b))
               in entries layers j blks' rest
             else
               if ht == [[BtEntry (fromIntegral j) []]]
                 then
                   let r0 = length (fst (blks !! b))
                       pvb = case at (layers !! fromIntegral p) b of
                         Just (v, _) -> v
                         Nothing -> []
                       added = [1 + pvb !! r | r <- [r0 .. length pvb - 1]]
                       newTail = 1 + tail_ (layers !! fromIntegral p) b
                       blks' =
                         updateBlk blks b (fst (blks !! b) ++ added) newTail
                           ++ [([], 0)]
                   in entries layers j blks' rest
                 else Left ErrRange
    updateBlk blks b v t = take b blks ++ [(v, t)] ++ drop (b + 1) blks

mnToLayers :: MnExpr -> Either Err [MultiCol]
mnToLayers mn = go [] 0
  where
    go layers j
      | j >= length mn = Right layers
      | otherwise = do
          (vals, tail) <- entries layers (mn !! j) 0 0
          go (layers ++ [norm [(vals, tail)]]) (j + 1)
    entries layers col idx tail = case col of
      [] -> Right ([], tail)
      (p, sep) : rest ->
        if sep == 0
          then
            if tail > 0
              then Left ErrRange
              else
                let v = 1 + val (layers !! fromIntegral p) 0 idx
                in do
                  (vals, tail') <- entries layers rest (idx + 1) tail
                  Right (v : vals, tail')
          else
            if sep == 1
              then
                if idx /= length col - 1
                  then Left ErrRange
                  else
                    if tail_ (layers !! fromIntegral p) 0 > 0
                      then Left ErrRange
                      else entries layers rest (idx + 1) 1
              else Left ErrRange

layersToBt :: [MultiCol] -> Either Err BtExpr
layersToBt layers = do
  ps <- toParents layers
  Right $ map (\(j, blks) -> buildCol ps j blks) (zip [0 ..] layers)
  where
    buildCol ps j blks = concatMap (blockEntries ps j) (zip [0 ..] blks)
    blockEntries ps j (b, (_, tb)) =
      let (fp, wp) = parenAt ps j b
      in if tb > 0
           then case wp of
             Nothing -> []
             Just wpIdx ->
               let r = dropTrail fp wpIdx
               in map (\p -> BtEntry (fromIntegral p) []) (take r fp)
                    ++ [BtEntry (fromIntegral wpIdx) [[BtEntry (fromIntegral j) []]]]
           else map (\p -> BtEntry (fromIntegral p) []) fp
    dropTrail fp wp = go (length fp)
      where
        go r
          | r > 0 && fp !! (r - 1) == wp = go (r - 1)
          | otherwise = r

layersToMn :: [MultiCol] -> Either Err MnExpr
layersToMn layers = do
  ps <- toParents layers
  Right $ map (\(j, blks) -> buildCol ps j blks) (zip [0 ..] layers)
  where
    buildCol ps j blks =
      if length blks > 1 || snd (blks !! 0) > 1
        then []
        else
          let (fp0, wp0) = parenAt ps j 0
              col = map (\p -> (fromIntegral p, 0)) fp0
           in case wp0 of
                Just wpIdx | snd (blks !! 0) == 1 -> col ++ [(fromIntegral wpIdx, 1)]
                _ -> col

shiftBt :: BtExpr -> Integer -> BtExpr
shiftBt x d = map (map (\e -> e {beParent = beParent e + d, beHeight = shiftBt (beHeight e) d})) x

shiftMn :: MnExpr -> Integer -> MnExpr
shiftMn x d = map (map (\(p, s) -> (p + d, s))) x

splitBt :: BtExpr -> Either Err [BtExpr]
splitBt x =
  let starts = [j | (j, c) <- zip [0 ..] x, null c]
  in if null starts || headDef 0 starts /= 0
       then Left ErrParse
       else
         let cuts = drop 1 starts ++ [length x]
         in Right [shiftBt (take (b - a) (drop a x)) (fromIntegral (- a)) | (a, b) <- zip starts cuts]

splitMn :: MnExpr -> Either Err [MnExpr]
splitMn x =
  let starts = [j | (j, c) <- zip [0 ..] x, null c]
  in if null starts || headDef 0 starts /= 0
       then Left ErrParse
       else
         let cuts = drop 1 starts ++ [length x]
         in Right [shiftMn (take (b - a) (drop a x)) (fromIntegral (- a)) | (a, b) <- zip starts cuts]

validateBt :: BtExpr -> Either Err ()
validateBt cols = go 0 cols
  where
    go _ [] = Right ()
    go j (c : cs) = do
      mapM_ (entry j) c
      go (j + 1) cs
    entry j e =
      let p = beParent e
       in if p < 0 || p >= fromIntegral j
            then Left ErrRange
            else validateHeight (beHeight e)
    validateHeight h = mapM_ colH h
    colH c = mapM_ entryH c
    entryH e =
      if beParent e < 0
        then Left ErrRange
        else validateHeight (beHeight e)

validateMn :: MnExpr -> Either Err ()
validateMn cols = go 0 cols
  where
    go _ [] = Right ()
    go j (c : cs) = do
      mapM_ (entry j) c
      go (j + 1) cs
    entry j (p, _) =
      if p < 0 || p >= fromIntegral j
        then Left ErrRange
        else Right ()

btCompToMn :: BtExpr -> Either Err MnExpr
btCompToMn comp = do
  if cmpBtExpr comp boundBt >= EQ
    then Left ErrRange
    else do
      validateBt comp
      layers <- btToLayers comp
      tri <- ordinaryToTriangular layers
      ordL <- triangularToOrdinary tri
      if not (eqLayers ordL layers)
        then Left ErrRange
        else do
          mn <- layersToMn tri
          if cmpMnExpr mn boundMn >= EQ
            then Left ErrRange
            else Right mn

mnCompToBt :: MnExpr -> Either Err BtExpr
mnCompToBt comp = do
  if cmpMnExpr comp boundMn >= EQ
    then Left ErrRange
    else do
      validateMn comp
      layers <- mnToLayers comp
      ordL <- triangularToOrdinary layers
      tri <- ordinaryToTriangular ordL
      if not (eqLayers tri layers)
        then Left ErrRange
        else do
          bt <- layersToBt ordL
          if cmpBtExpr bt boundBt >= EQ
            then Left ErrRange
            else Right bt

ordinaryToTriangular :: [MultiCol] -> Either Err [MultiCol]
ordinaryToTriangular matrix
  | null matrix = Right []
  | otherwise = do
      let bMax = maximum (map length matrix)
      cur <- foldM step matrix [bMax - 1, bMax - 2 .. 1]
      ordToTriStage3 cur
  where
    step cur b = do
      c1 <- expandFinBlock cur b
      expandWBlock c1 (b - 1)

triangularToOrdinary :: [MultiCol] -> Either Err [MultiCol]
triangularToOrdinary matrix
  | null matrix = Right []
  | otherwise = do
      cur0 <- triToOrdStage3 matrix
      let bMax = maximum (map length cur0)
      loop cur0 0 bMax
  where
    loop cur b bMax
      | b + 1 >= bMax = Right cur
      | otherwise = do
          c1 <- undoExpandWBlock cur b
          c2 <- undoExpandFinBlock c1 (b + 1)
          loop c2 (b + 1) bMax

-- ω-Y <-> ωMN 山脉互译

vcmp :: [Integer] -> [Integer] -> Ordering
vcmp a b
  | length a /= length b = compare (length a) (length b)
  | otherwise = cmpFrom (length a - 1)
  where
    cmpFrom i
      | i < 0 = EQ
      | otherwise = case compare (a !! i) (b !! i) of
          EQ -> cmpFrom (i - 1)
          o -> o

vinc :: [Integer] -> Int -> [Integer]
vinc y d =
  let c = if d >= length y then y ++ replicate (d + 1 - length y) 0 else y
      zeroed = [if i < d then 0 else v | (i, v) <- zip [0 ..] c]
   in take d zeroed ++ [c !! d + 1] ++ drop (d + 1) zeroed

dimDiff :: [Integer] -> [Integer] -> Int
dimDiff c1 c2 = go (max (length c1) (length c2) - 1)
  where
    go d
      | d < 0 = -1
      | otherwise =
          let v1 = if d < length c1 then c1 !! d else 0
              v2 = if d < length c2 then c2 !! d else 0
           in if v1 /= v2 then d else go (d - 1)

-- 前向山图节点：ld=左父，ru=右上，rd=右下。
data YNode = YNode
  { ynVal :: Maybe Integer
  , ynX :: Int
  , ynY :: [Integer]
  , ynLd :: Maybe (Int, Int)
  , ynRu :: Maybe (Int, Int)
  , ynRd :: Maybe (Int, Int)
  }

type Ref = (Int, Int)

nodeAt :: [[(Int, YNode)]] -> Ref -> YNode
nodeAt mountain (col, key) =
  case at mountain col of
    Just nodes ->
      case filter (\(kk, _) -> kk == key) nodes of
        ((_, n) : _) -> n
        [] -> phantomNode
    Nothing -> phantomNode
  where
    phantomNode = YNode Nothing 0 [] Nothing Nothing Nothing

omegaYToOmnCore :: [Integer] -> Either Err MnExpr
omegaYToOmnCore seq = go [] [] 0 seq
  where
    go mountain mnCols i rest
      | null rest = Right (reverse mnCols)
      | otherwise =
          let val = headDef 0 rest
           in if val < 1
                then Left ErrParse
                else do
                  (nodes, mnCol, mountain') <- buildCol mountain i val
                  go (mountain ++ [nodes]) (mnCol : mnCols) (i + 1) (tailDef [] rest)

    buildCol mountain i val =
      let phantom = YNode Nothing i [] Nothing Nothing Nothing
          bottom =
            YNode
              (Just val)
              i
              [1]
              (if i > 0 then Just (i - 1, 1) else Nothing)
              Nothing
              (Just (i, 1))
          phantom' = phantom {ynRu = Just (i, 0)}
          nodes = [(0, bottom), (1, phantom')]
       in loop mountain nodes (i, 0) []
      where
        loop mountain nodes headRef mnCol =
          let entry = nodeAt (mountain ++ [nodes]) headRef
           in case ynVal entry of
                Just v
                  | v > 1 -> do
                      parentRef <- walkUp mountain nodes headRef
                      let parent = nodeAt (mountain ++ [nodes]) parentRef
                          d = dimDiff (ynY parent) (ynY entry) + 1
                          px = fromIntegral (ynX parent)
                          mnCol' =
                            if d > 0 && not (null mnCol) && fst (last mnCol) == px && snd (last mnCol) == 0
                              then init mnCol ++ [(px, fromIntegral d)]
                              else mnCol ++ [(px, fromIntegral d)]
                          ne =
                            YNode
                              (Just (v - fromMaybe 0 (ynVal parent)))
                              i
                              (vinc (ynY entry) d)
                              (Just parentRef)
                              Nothing
                              (Just headRef)
                          nodes' = updateNode headRef nodes (\n -> n {ynRu = Just (i, length nodes)})
                          nodes'' = nodes' ++ [(length nodes, ne)]
                      loop mountain nodes'' (i, length nodes) mnCol'
                _ -> Right (nodes, mnCol, mountain)
        walkUp mountain nodes entryRef = go entryRef
          where
            entryNode = nodeAt (mountain ++ [nodes]) entryRef
            go parentRef =
              let parentNode = nodeAt (mountain ++ [nodes]) parentRef
               in case ynLd parentNode of
                    Nothing -> Left ErrParse
                    Just upRef ->
                      let up = followRu mountain nodes upRef parentRef
                          upNode = nodeAt (mountain ++ [nodes]) up
                       in case ynVal upNode of
                            Just pv ->
                              case ynVal entryNode of
                                Just ev | pv < ev -> Right up
                                _ -> go up
                            Nothing -> Left ErrParse
        followRu mountain nodes upRef parentRef =
          let up = nodeAt (mountain ++ [nodes]) upRef
              parentNode = nodeAt (mountain ++ [nodes]) parentRef
           in case ynRu up of
                Nothing -> upRef
                Just ruRef ->
                  if vcmp (ynY (nodeAt (mountain ++ [nodes]) ruRef)) (ynY parentNode) /= GT
                    then followRu mountain nodes ruRef parentRef
                    else upRef

updateNode :: Ref -> [(Int, YNode)] -> (YNode -> YNode) -> [(Int, YNode)]
updateNode (col, key) nodes f =
  map (\(k, n) -> if k == key then (k, f n) else (k, n)) nodes

-- 反向山图节点：pnode 为指向左列父节点的引用。
data RNode = RNode
  { rnVal :: Maybe Integer
  , rnX :: Int
  , rnY :: [Integer]
  , rnRu :: Maybe Ref
  , rnPnode :: Maybe Ref
  }
  deriving (Show)

rNodeAt :: [[(Int, RNode)]] -> Ref -> RNode
rNodeAt mountain (col, key) =
  case at mountain col of
    Just nodes ->
      case filter (\(kk, _) -> kk == key) nodes of
        ((_, n) : _) -> n
        [] -> RNode Nothing 0 [] Nothing Nothing
    Nothing -> RNode Nothing 0 [] Nothing Nothing

omnToOmegaYCore :: MnExpr -> Either Err [Integer]
omnToOmegaYCore mn = go [] [] 0 mn
  where
    go mountain seq i rest
      | null rest = Right (reverse seq)
      | otherwise = do
          (nodes, mountain') <- buildCol mountain i (headDef [] rest)
          let bottom = lookupNode nodes 1
              seq' = maybe id (:) (rnVal bottom) seq
          go (mountain ++ [nodes]) seq' (i + 1) (tailDef [] rest)

    buildCol mountain i colEntries = do
      let phantom = RNode Nothing i [] Nothing Nothing
          bottom = RNode Nothing i [1] Nothing Nothing
          phantom' = phantom {rnRu = Just (i, 1)}
          nodes0 = [(0, phantom'), (1, bottom)]
      (nodes1, _) <- foldM (entry mountain i) (nodes0, [1]) colEntries
      let ordered = sortByKey nodes1
          setLast = map (\(k, n) -> if k == fst (last ordered) then (k, n {rnVal = Just 1}) else (k, n)) ordered
      ordered' <- backward mountain setLast
      let stored = case ordered' of
            (x : xs) -> reverse xs ++ [x]
            [] -> []
      Right (stored, mountain)

    entry mountain i (nodes, curY) (px, sep) = do
      let pxI = fromIntegral px
          pcol = mountain !! pxI
      (k0, pnode0) <- findPNode pcol curY
      if sep > 0
        then do
          (nodesA, curYA) <-
            if rnY pnode0 == curY
              then
                let nextY0 = vinc curY 0
                    nd0 = RNode Nothing i nextY0 Nothing (Just (pxI, k0))
                in Right (appendNode nodes nd0, nextY0)
              else Right (nodes, curY)
          (k1, _) <- findPNode pcol curYA
          let nextY = vinc curYA (fromIntegral sep)
              nd = RNode Nothing i nextY Nothing (Just (pxI, k1))
          Right (appendNode nodesA nd, nextY)
        else do
          (k1, _) <- findPNode pcol curY
          let nextY = vinc curY 0
              nd = RNode Nothing i nextY Nothing (Just (pxI, k1))
          Right (appendNode nodes nd, nextY)

    findPNode pcol curY =
      case filter (\(_, n) -> rnVal n /= Nothing && vcmp (rnY n) curY /= GT) pcol of
        ((k, n) : _) -> Right (k, n)
        [] -> Left ErrParse

    appendNode nodes nd = nodes ++ [(length nodes, nd)]

    backward mountain ordered = walk ordered (length ordered - 2)
      where
        walk nodes k
          | k < 1 = Right nodes
          | otherwise = do
              let succN = lookupNode nodes (k + 1)
              case (rnVal succN, rnPnode succN) of
                (Just nv, Just pRef) ->
                  let pVal = rnVal (rNodeAt mountain pRef)
                  in case pVal of
                    Just pv -> do
                      nodes' <- setVal nodes k (Just (nv + pv))
                      walk nodes' (k - 1)
                    Nothing -> Left ErrParse
                _ -> Left ErrParse

lookupNode :: [(Int, RNode)] -> Int -> RNode
lookupNode nodes k =
  case filter (\(kk, _) -> kk == k) nodes of
    ((_, n) : _) -> n
    [] -> RNode Nothing 0 [] Nothing Nothing

setVal :: [(Int, RNode)] -> Int -> Maybe Integer -> Either Err [(Int, RNode)]
setVal nodes k v = Right (map (\(kk, n) -> if kk == k then (kk, n {rnVal = v}) else (kk, n)) nodes)

sortByKey :: [(Int, a)] -> [(Int, a)]
sortByKey = sortOn fst

-- 公开 API：六向互译

splitComma :: String -> [String]
splitComma s =
  let (a, b) = break (== ',') s
   in case b of
        [] -> [a]
        (_ : rest) -> a : splitComma rest

parseOmegaYSeq :: String -> Either Err [Integer]
parseOmegaYSeq s =
  let tokens = filter (not . null) (map (filter (/= ' ')) (splitComma s))
   in if null tokens
        then Left ErrParse
        else mapM parseOne tokens
  where
    parseOne tok =
      if all isDigitC tok
        then let v = readDigits tok in if v < 1 then Left ErrParse else Right v
        else Left ErrParse

btbmsToOmnExpr :: BtExpr -> Either Err MnExpr
btbmsToOmnExpr x = do
  if cmpBtExpr x boundBt >= EQ
    then Left ErrRange
    else do
      parts <- splitBt x
      go [] parts
  where
    go out [] = Right out
    go out (c : cs) = do
      mn <- btCompToMn c
      go (out ++ shiftMn mn (fromIntegral (length out))) cs

omnToBtbmsExpr :: MnExpr -> Either Err BtExpr
omnToBtbmsExpr x = do
  if cmpMnExpr x boundMn >= EQ
    then Left ErrRange
    else do
      parts <- splitMn x
      go [] parts
  where
    go out [] = Right out
    go out (c : cs) = do
      bt <- mnCompToBt c
      go (out ++ shiftBt bt (fromIntegral (length out))) cs

btbmsToOmn :: String -> Either String String
btbmsToOmn s
  | null s = Left kParseError
  | otherwise = case parseBt s of
      Left _ -> Left kParseError
      Right x -> case btbmsToOmnExpr x of
        Left e -> Left (errText e)
        Right out -> Right (showMn out)

omnToBtbms :: String -> Either String String
omnToBtbms s
  | null s = Left kParseError
  | otherwise = case parseMn s of
      Left _ -> Left kParseError
      Right x -> case omnToBtbmsExpr x of
        Left e -> Left (errText e)
        Right out -> Right (showBt out)

omegaYToOmn :: String -> Either String String
omegaYToOmn s
  | null s = Left kParseError
  | otherwise = case parseOmegaYSeq s of
      Left e -> Left (errText e)
      Right seq -> case omegaYToOmnCore seq of
        Left e -> Left (errText e)
        Right mn -> Right (showMn mn)

omnToOmegaY :: String -> Either String String
omnToOmegaY s
  | null s = Left kParseError
  | otherwise = case parseMn s of
      Left _ -> Left kParseError
      Right mn -> case omnToOmegaYCore mn of
        Left e -> Left (errText e)
        Right seq -> Right (intercalate "," (map show seq))

omegaYToBtbms :: String -> Either String String
omegaYToBtbms s = do
  mnStr <- omegaYToOmn s
  omnToBtbms mnStr

btbmsToOmegaY :: String -> Either String String
btbmsToOmegaY s = do
  omnStr <- btbmsToOmn s
  omnToOmegaY omnStr
